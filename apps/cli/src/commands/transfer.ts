import { Command } from 'commander';
import chalk from 'chalk';
import ora from 'ora';
import axios from 'axios';
import inquirer from 'inquirer';
import { v4 as uuidv4 } from 'uuid';

interface AccountSummary {
  account_number: string;
  routing_number: string;
  account_holder_name: string;
  bank_name: string;
  balance: number;
  currency: string;
  country: string;
  status: string;
}

interface TransferResult {
  transfer_id: string;
  status: string;
  amount: number;
  currency: string;
  failure_reason?: string;
}

const US_BANK_URL = process.env.US_BANK_URL || 'http://localhost:8181';
const CA_BANK_URL = process.env.CA_BANK_URL || 'http://localhost:8182';

export const transferCommand = new Command('transfer')
  .description('Interactive cross-border transfer')
  .action(async () => {
    console.log(chalk.blue.bold('\n💸 APEX Interactive Transfer\n'));
    console.log(chalk.gray('─'.repeat(50)));

    try {
      // Step 1: Fetch accounts from both banks
      const fetchSpinner = ora('Fetching available accounts...').start();
      
      let usAccounts: AccountSummary[] = [];
      let caAccounts: AccountSummary[] = [];
      
      try {
        const [usResponse, caResponse] = await Promise.all([
          axios.get<AccountSummary[]>(`${US_BANK_URL}/api/v1/accounts`),
          axios.get<AccountSummary[]>(`${CA_BANK_URL}/api/v1/accounts`)
        ]);
        usAccounts = usResponse.data;
        caAccounts = caResponse.data;
        fetchSpinner.succeed(`Found ${usAccounts.length} US accounts and ${caAccounts.length} CA accounts`);
      } catch (error) {
        fetchSpinner.fail('Failed to fetch accounts. Are the bank services running?');
        console.log(chalk.yellow('\n💡 Tip: Run `docker compose up -d fake-bank-us fake-bank-ca` first\n'));
        process.exit(1);
      }

      const allAccounts = [
        ...usAccounts.map(a => ({ ...a, region: 'US' as const })),
        ...caAccounts.map(a => ({ ...a, region: 'CA' as const }))
      ];

      if (allAccounts.length === 0) {
        console.log(chalk.yellow('\n⚠️  No accounts found. Please seed the database.\n'));
        process.exit(1);
      }

      // Format account for display
      const formatAccount = (acc: AccountSummary & { region: string }) => {
        const flag = acc.region === 'US' ? '🇺🇸' : '🇨🇦';
        const balance = acc.balance.toLocaleString('en-US', { minimumFractionDigits: 2 });
        return `${flag} ${acc.account_holder_name} (${acc.bank_name}) - ${acc.currency} $${balance}`;
      };

      const formatAccountShort = (acc: AccountSummary & { region: string }) => {
        return `${acc.account_number} @ ${acc.routing_number}`;
      };

      console.log('');

      // Step 2: Select source account
      const { sourceIndex } = await inquirer.prompt<{ sourceIndex: number }>([
        {
          type: 'list',
          name: 'sourceIndex',
          message: chalk.cyan('Select SOURCE account (debit from):'),
          choices: allAccounts.map((acc, idx) => ({
            name: `${formatAccount(acc)}\n     ${chalk.gray(formatAccountShort(acc))}`,
            value: idx,
            short: `${acc.account_holder_name} (${acc.currency})`
          })),
          pageSize: 10
        }
      ]);

      const sourceAccount = allAccounts[sourceIndex];

      // Step 3: Select destination account (filter out same account)
      const destAccounts = allAccounts.filter((_, idx) => idx !== sourceIndex);
      
      const { destIndex } = await inquirer.prompt<{ destIndex: number }>([
        {
          type: 'list',
          name: 'destIndex',
          message: chalk.cyan('Select DESTINATION account (credit to):'),
          choices: destAccounts.map((acc, idx) => ({
            name: `${formatAccount(acc)}\n     ${chalk.gray(formatAccountShort(acc))}`,
            value: idx,
            short: `${acc.account_holder_name} (${acc.currency})`
          })),
          pageSize: 10
        }
      ]);

      const destAccount = destAccounts[destIndex];

      // Step 4: Enter amount
      const { amount } = await inquirer.prompt<{ amount: string }>([
        {
          type: 'input',
          name: 'amount',
          message: chalk.cyan(`Enter amount to transfer (${sourceAccount.currency}):`),
          default: '100.00',
          validate: (input) => {
            const num = parseFloat(input);
            if (isNaN(num) || num <= 0) {
              return 'Please enter a valid positive amount';
            }
            if (num > sourceAccount.balance) {
              return `Insufficient funds. Available: ${sourceAccount.currency} $${sourceAccount.balance.toLocaleString('en-US', { minimumFractionDigits: 2 })}`;
            }
            return true;
          }
        }
      ]);

      const transferAmount = parseFloat(amount);

      // Calculate FX if cross-currency
      const isCrossCurrency = sourceAccount.currency !== destAccount.currency;
      let fxRate = 1.0;
      let destAmount = transferAmount;

      if (isCrossCurrency) {
        fxRate = sourceAccount.currency === 'USD' ? 1.35 : 0.74;  // Simulated rates
        destAmount = transferAmount * fxRate;
      }

      // Step 5: Confirmation
      console.log(chalk.gray('\n' + '─'.repeat(50)));
      console.log(chalk.white.bold('\n📋 Transfer Summary\n'));
      
      console.log(chalk.gray('From:'));
      console.log(`  ${sourceAccount.region === 'US' ? '🇺🇸' : '🇨🇦'} ${chalk.white(sourceAccount.account_holder_name)}`);
      console.log(`  ${chalk.gray(sourceAccount.bank_name)} - ${sourceAccount.account_number}`);
      console.log(`  Balance: ${chalk.green(`$${sourceAccount.balance.toLocaleString('en-US', { minimumFractionDigits: 2 })} ${sourceAccount.currency}`)}`);
      
      console.log(chalk.gray('\nTo:'));
      console.log(`  ${destAccount.region === 'US' ? '🇺🇸' : '🇨🇦'} ${chalk.white(destAccount.account_holder_name)}`);
      console.log(`  ${chalk.gray(destAccount.bank_name)} - ${destAccount.account_number}`);
      console.log(`  Balance: ${chalk.green(`$${destAccount.balance.toLocaleString('en-US', { minimumFractionDigits: 2 })} ${destAccount.currency}`)}`);

      console.log(chalk.gray('\nAmount:'));
      console.log(`  ${chalk.yellow.bold(`$${transferAmount.toLocaleString('en-US', { minimumFractionDigits: 2 })} ${sourceAccount.currency}`)}`);
      
      if (isCrossCurrency) {
        console.log(chalk.gray('\nFX Conversion:'));
        console.log(`  Rate: 1 ${sourceAccount.currency} = ${fxRate} ${destAccount.currency}`);
        console.log(`  Destination receives: ${chalk.green.bold(`$${destAmount.toLocaleString('en-US', { minimumFractionDigits: 2 })} ${destAccount.currency}`)}`);
      }

      console.log('');

      const { confirm } = await inquirer.prompt<{ confirm: boolean }>([
        {
          type: 'confirm',
          name: 'confirm',
          message: chalk.cyan('Proceed with this transfer?'),
          default: true
        }
      ]);

      if (!confirm) {
        console.log(chalk.yellow('\n❌ Transfer cancelled.\n'));
        process.exit(0);
      }

      // Step 6: Execute transfer
      console.log('');
      const idempotencyKey = uuidv4();

      // Debit from source
      const debitSpinner = ora(`Debiting ${sourceAccount.currency} $${transferAmount.toFixed(2)} from ${sourceAccount.account_holder_name}...`).start();
      
      const sourceUrl = sourceAccount.region === 'US' ? US_BANK_URL : CA_BANK_URL;
      
      try {
        const debitResult = await axios.post<TransferResult>(`${sourceUrl}/api/v1/transfers`, {
          transfer_type: 'debit',
          routing_number: sourceAccount.routing_number,
          account_number: sourceAccount.account_number,
          amount: transferAmount.toFixed(2),
          currency: sourceAccount.currency,
          reference: `APEX-TRANSFER-${idempotencyKey.slice(0, 8)}`,
          idempotency_key: `debit-${idempotencyKey}`
        });

        if (debitResult.data.status === 'failed') {
          debitSpinner.fail(`Debit failed: ${debitResult.data.failure_reason}`);
          process.exit(1);
        }
        debitSpinner.succeed(`Debited ${sourceAccount.currency} $${transferAmount.toFixed(2)} from ${sourceAccount.account_holder_name}`);
      } catch (error: any) {
        debitSpinner.fail(`Debit failed: ${error.message}`);
        process.exit(1);
      }

      // Credit to destination
      const creditSpinner = ora(`Crediting ${destAccount.currency} $${destAmount.toFixed(2)} to ${destAccount.account_holder_name}...`).start();
      
      const destUrl = destAccount.region === 'US' ? US_BANK_URL : CA_BANK_URL;
      
      try {
        const creditResult = await axios.post<TransferResult>(`${destUrl}/api/v1/transfers`, {
          transfer_type: 'credit',
          routing_number: destAccount.routing_number,
          account_number: destAccount.account_number,
          amount: destAmount.toFixed(2),
          currency: destAccount.currency,
          reference: `APEX-TRANSFER-${idempotencyKey.slice(0, 8)}`,
          idempotency_key: `credit-${idempotencyKey}`
        });

        if (creditResult.data.status === 'failed') {
          creditSpinner.fail(`Credit failed: ${creditResult.data.failure_reason}`);
          // In production, would need to reverse the debit
          console.log(chalk.red('\n⚠️  Transfer partially failed. Manual intervention may be required.\n'));
          process.exit(1);
        }
        creditSpinner.succeed(`Credited ${destAccount.currency} $${destAmount.toFixed(2)} to ${destAccount.account_holder_name}`);
      } catch (error: any) {
        creditSpinner.fail(`Credit failed: ${error.message}`);
        process.exit(1);
      }

      // Step 7: Fetch updated balances
      const balanceSpinner = ora('Fetching updated balances...').start();
      
      try {
        const [sourceBalance, destBalance] = await Promise.all([
          axios.post(`${sourceUrl}/api/v1/accounts/balance`, {
            routing_number: sourceAccount.routing_number,
            account_number: sourceAccount.account_number
          }),
          axios.post(`${destUrl}/api/v1/accounts/balance`, {
            routing_number: destAccount.routing_number,
            account_number: destAccount.account_number
          })
        ]);

        balanceSpinner.succeed('Balances updated');

        // Display results
        console.log(chalk.gray('\n' + '─'.repeat(50)));
        console.log(chalk.green.bold('\n✅ Transfer Completed Successfully!\n'));

        console.log(chalk.white('Balance Changes:'));
        console.log(`\n  ${sourceAccount.region === 'US' ? '🇺🇸' : '🇨🇦'} ${sourceAccount.account_holder_name}:`);
        console.log(`     Before: $${sourceAccount.balance.toLocaleString('en-US', { minimumFractionDigits: 2 })} ${sourceAccount.currency}`);
        console.log(`     After:  ${chalk.yellow(`$${sourceBalance.data.available_balance} ${sourceAccount.currency}`)}`);
        console.log(`     Change: ${chalk.red(`-$${transferAmount.toFixed(2)} ${sourceAccount.currency}`)}`);

        console.log(`\n  ${destAccount.region === 'US' ? '🇺🇸' : '🇨🇦'} ${destAccount.account_holder_name}:`);
        console.log(`     Before: $${destAccount.balance.toLocaleString('en-US', { minimumFractionDigits: 2 })} ${destAccount.currency}`);
        console.log(`     After:  ${chalk.yellow(`$${destBalance.data.available_balance} ${destAccount.currency}`)}`);
        console.log(`     Change: ${chalk.green(`+$${destAmount.toFixed(2)} ${destAccount.currency}`)}`);

        if (isCrossCurrency) {
          console.log(chalk.gray(`\n  FX Rate Applied: 1 ${sourceAccount.currency} = ${fxRate} ${destAccount.currency}`));
        }

        console.log(chalk.gray(`\n  Reference: APEX-TRANSFER-${idempotencyKey.slice(0, 8)}`));
        console.log('');

      } catch (error) {
        balanceSpinner.warn('Could not fetch updated balances');
        console.log(chalk.green.bold('\n✅ Transfer completed!\n'));
      }

    } catch (error: any) {
      if (error.name === 'ExitPromptError') {
        console.log(chalk.yellow('\n\n❌ Transfer cancelled.\n'));
        process.exit(0);
      }
      console.error(chalk.red(`\n❌ Error: ${error.message}\n`));
      process.exit(1);
    }
  });

// Quick transfer subcommand (non-interactive)
export const quickTransferCommand = new Command('quick')
  .description('Quick transfer with parameters')
  .requiredOption('--from <account>', 'Source account number')
  .requiredOption('--to <account>', 'Destination account number')
  .requiredOption('--amount <amount>', 'Amount to transfer')
  .option('--from-bank <bank>', 'Source bank (us/ca)', 'us')
  .option('--to-bank <bank>', 'Destination bank (us/ca)', 'ca')
  .action(async (options) => {
    console.log(chalk.blue.bold('\n⚡ APEX Quick Transfer\n'));

    const sourceUrl = options.fromBank === 'us' ? US_BANK_URL : CA_BANK_URL;
    const destUrl = options.toBank === 'us' ? US_BANK_URL : CA_BANK_URL;
    const sourceCurrency = options.fromBank === 'us' ? 'USD' : 'CAD';
    const destCurrency = options.toBank === 'us' ? 'USD' : 'CAD';
    const routingFrom = options.fromBank === 'us' ? '021000021' : '001004321';
    const routingTo = options.toBank === 'us' ? '021000021' : '001004321';

    const amount = parseFloat(options.amount);
    const fxRate = sourceCurrency === destCurrency ? 1.0 : (sourceCurrency === 'USD' ? 1.35 : 0.74);
    const destAmount = amount * fxRate;
    const idempotencyKey = uuidv4();

    const debitSpinner = ora('Processing debit...').start();
    
    try {
      await axios.post(`${sourceUrl}/api/v1/transfers`, {
        transfer_type: 'debit',
        routing_number: routingFrom,
        account_number: options.from,
        amount: amount.toFixed(2),
        currency: sourceCurrency,
        reference: `APEX-QUICK-${idempotencyKey.slice(0, 8)}`,
        idempotency_key: `debit-${idempotencyKey}`
      });
      debitSpinner.succeed('Debit completed');

      const creditSpinner = ora('Processing credit...').start();
      await axios.post(`${destUrl}/api/v1/transfers`, {
        transfer_type: 'credit',
        routing_number: routingTo,
        account_number: options.to,
        amount: destAmount.toFixed(2),
        currency: destCurrency,
        reference: `APEX-QUICK-${idempotencyKey.slice(0, 8)}`,
        idempotency_key: `credit-${idempotencyKey}`
      });
      creditSpinner.succeed('Credit completed');

      console.log(chalk.green.bold('\n✅ Transfer completed!'));
      console.log(`   ${sourceCurrency} $${amount.toFixed(2)} → ${destCurrency} $${destAmount.toFixed(2)}`);
      if (sourceCurrency !== destCurrency) {
        console.log(chalk.gray(`   FX Rate: 1 ${sourceCurrency} = ${fxRate} ${destCurrency}`));
      }
      console.log('');

    } catch (error: any) {
      debitSpinner.fail(`Transfer failed: ${error.message}`);
      process.exit(1);
    }
  });

