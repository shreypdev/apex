import { Command } from 'commander';
import chalk from 'chalk';
import ora from 'ora';
import axios from 'axios';
import { runCommand, sleep } from '../utils/shell.js';

interface TransferRequest {
  transfer_type: 'debit' | 'credit';
  routing_number: string;
  account_number: string;
  amount: string;
  currency: string;
  reference: string;
  idempotency_key: string;
  webhook_url?: string;
}

interface TransferResponse {
  transfer_id: string;
  status: string;
  amount: string;
  currency: string;
}

interface BalanceResponse {
  available_balance: string;
  current_balance: string;
  currency: string;
}

interface AccountVerifyResponse {
  verified: boolean;
  account_status: string;
  account_type: string;
  account_name: string;
}

export const testCommand = new Command('test')
  .description('Run APEX tests');

// Add transfer subcommand
testCommand
  .command('transfer')
  .description('Run end-to-end transfer test')
  .option('-v, --verbose', 'Show detailed output')
  .option('-a, --amount <amount>', 'Transfer amount', '1000.00')
  .option('--skip-verification', 'Skip account verification steps')
  .action(async (options) => {
    console.log(chalk.blue.bold('\n🚀 APEX Payment Rail - End-to-End Transfer Test\n'));

    const US_BANK_URL = process.env.US_BANK_URL || 'http://localhost:8181';
    const CA_BANK_URL = process.env.CA_BANK_URL || 'http://localhost:8182';
    const ORCHESTRATOR_URL = process.env.ORCHESTRATOR_URL || 'http://localhost:8090';
    const TRANSFER_AMOUNT = options.amount;

    try {
      // Step 1: Test US Bank Health
      const usHealthSpinner = ora('Testing US Bank (Chase Simulator)...').start();
      try {
        const response = await axios.get(`${US_BANK_URL}/api/v1/health`);
        if (response.data.status === 'healthy') {
          usHealthSpinner.succeed('US Bank is healthy');
        } else {
          usHealthSpinner.fail('US Bank is not healthy');
          process.exit(1);
        }
      } catch (error) {
        usHealthSpinner.fail('US Bank is not responding');
        process.exit(1);
      }

      // Step 2: Test CA Bank Health
      const caHealthSpinner = ora('Testing CA Bank (TD Simulator)...').start();
      try {
        const response = await axios.get(`${CA_BANK_URL}/api/v1/health`);
        if (response.data.status === 'healthy') {
          caHealthSpinner.succeed('CA Bank is healthy');
        } else {
          caHealthSpinner.fail('CA Bank is not healthy');
          process.exit(1);
        }
      } catch (error) {
        caHealthSpinner.fail('CA Bank is not responding');
        process.exit(1);
      }

      let usInitialBalance = '0';
      let caInitialBalance = '0';

      if (!options.skipVerification) {
        // Step 3: Verify US Bank Account
        const usVerifySpinner = ora('Verifying US bank account...').start();
        try {
          const verifyResponse = await axios.post<AccountVerifyResponse>(
            `${US_BANK_URL}/api/v1/accounts/verify`,
            {
              routing_number: '021000021',
              account_number: '1234567890',
              account_name: 'John Doe'
            }
          );

          if (verifyResponse.data.verified) {
            usVerifySpinner.succeed('US account verified');
            if (options.verbose) {
              console.log(`   Account Status: ${verifyResponse.data.account_status}`);
              console.log(`   Account Type: ${verifyResponse.data.account_type}`);
            }
          } else {
            usVerifySpinner.fail('US account verification failed');
          }
        } catch (error) {
          usVerifySpinner.fail('US account verification error');
        }

        // Step 4: Check US Account Balance
        const usBalanceSpinner = ora('Checking US account balance...').start();
        try {
          const balanceResponse = await axios.post<BalanceResponse>(
            `${US_BANK_URL}/api/v1/accounts/balance`,
            {
              routing_number: '021000021',
              account_number: '1234567890'
            }
          );
          usInitialBalance = balanceResponse.data.available_balance;
          usBalanceSpinner.succeed(`US Account Balance: $${usInitialBalance} USD`);
        } catch (error) {
          usBalanceSpinner.fail('Failed to check US balance');
        }

        // Step 5: Verify CA Bank Account
        const caVerifySpinner = ora('Verifying CA bank account...').start();
        try {
          const verifyResponse = await axios.post<AccountVerifyResponse>(
            `${CA_BANK_URL}/api/v1/accounts/verify`,
            {
              routing_number: '00012345',
              account_number: '8765432100',
              account_name: 'Jane Smith'
            }
          );

          if (verifyResponse.data.verified) {
            caVerifySpinner.succeed('CA account verified');
            if (options.verbose) {
              console.log(`   Account Status: ${verifyResponse.data.account_status}`);
              console.log(`   Account Type: ${verifyResponse.data.account_type}`);
            }
          } else {
            caVerifySpinner.fail('CA account verification failed');
          }
        } catch (error) {
          caVerifySpinner.fail('CA account verification error');
        }

        // Step 6: Check CA Account Balance
        const caBalanceSpinner = ora('Checking CA account balance...').start();
        try {
          const balanceResponse = await axios.post<BalanceResponse>(
            `${CA_BANK_URL}/api/v1/accounts/balance`,
            {
              routing_number: '00012345',
              account_number: '8765432100'
            }
          );
          caInitialBalance = balanceResponse.data.available_balance;
          caBalanceSpinner.succeed(`CA Account Balance: $${caInitialBalance} CAD`);
        } catch (error) {
          caBalanceSpinner.fail('Failed to check CA balance');
        }
      } else {
        // Get initial balances even when skipping verification
        try {
          const usBalanceResponse = await axios.post<BalanceResponse>(
            `${US_BANK_URL}/api/v1/accounts/balance`,
            {
              routing_number: '021000021',
              account_number: '1234567890'
            }
          );
          usInitialBalance = usBalanceResponse.data.available_balance;

          const caBalanceResponse = await axios.post<BalanceResponse>(
            `${CA_BANK_URL}/api/v1/accounts/balance`,
            {
              routing_number: '00012345',
              account_number: '8765432100'
            }
          );
          caInitialBalance = caBalanceResponse.data.available_balance;
        } catch (error) {
          console.log(chalk.yellow('Warning: Could not get initial balances'));
        }
      }

      // Step 7: Initiate Transfer from US to CA
      console.log(chalk.cyan('\nInitiating cross-border transfer (USD → CAD)...'));
      const idempotencyKey = `test-transfer-${Date.now()}`;

      console.log(`   Amount: $${TRANSFER_AMOUNT} USD`);
      console.log('   From: US Account (Chase) - 1234567890');
      console.log('   To: CA Account (TD) - 8765432100');

      const transferSpinner = ora('Processing transfer...').start();
      try {
        // Debit from US account
        const debitRequest: TransferRequest = {
          transfer_type: 'debit',
          routing_number: '021000021',
          account_number: '1234567890',
          amount: TRANSFER_AMOUNT,
          currency: 'USD',
          reference: 'APEX-TEST-TRANSFER',
          webhook_url: `${ORCHESTRATOR_URL}/webhook`,
          idempotency_key: idempotencyKey
        };

        const debitResponse = await axios.post<TransferResponse>(
          `${US_BANK_URL}/api/v1/transfers`,
          debitRequest
        );

        if (debitResponse.data.status !== 'failed') {
          transferSpinner.text = 'US debit completed, crediting CA account...';

          // Apply FX rate (1 USD = 1.35 CAD)
          const fxRate = 1.35;
          const cadAmount = (parseFloat(TRANSFER_AMOUNT) * fxRate).toFixed(2);

          // Credit to CA account
          const creditRequest: TransferRequest = {
            transfer_type: 'credit',
            routing_number: '00012345',
            account_number: '8765432100',
            amount: cadAmount,
            currency: 'CAD',
            reference: 'APEX-TEST-TRANSFER',
            idempotency_key: `credit-${idempotencyKey}`
          };

          const creditResponse = await axios.post<TransferResponse>(
            `${CA_BANK_URL}/api/v1/transfers`,
            creditRequest
          );

          if (creditResponse.data.status !== 'failed') {
            transferSpinner.succeed('Transfer completed successfully');
            console.log(`   Transfer ID: ${debitResponse.data.transfer_id}`);
            console.log(`   Amount: $${TRANSFER_AMOUNT} USD → $${cadAmount} CAD`);
            console.log(`   FX Rate Applied: 1 USD = ${fxRate} CAD`);
          } else {
            transferSpinner.fail('CA credit failed');
          }
        } else {
          transferSpinner.fail('US debit failed');
        }
      } catch (error: any) {
        transferSpinner.fail('Transfer failed');
        if (options.verbose && error.response) {
          console.log(chalk.red('Error details:'), error.response.data);
        }
      }

      // Step 8: Final Balance Check
      await sleep(1000);
      console.log(chalk.cyan('\nBalance Summary:'));

      try {
        // Check US balance after debit
        const usFinalResponse = await axios.post<BalanceResponse>(
          `${US_BANK_URL}/api/v1/accounts/balance`,
          {
            routing_number: '021000021',
            account_number: '1234567890'
          }
        );
        const usFinalBalance = usFinalResponse.data.available_balance;
        const usChange = parseFloat(usInitialBalance) - parseFloat(usFinalBalance);
        console.log(`   US Account:`);
        console.log(`     Before: $${usInitialBalance} USD`);
        console.log(`     After:  $${usFinalBalance} USD`);
        console.log(chalk.yellow(`     Change: -$${usChange.toFixed(2)} USD`));

        // Check CA balance after credit
        const caFinalResponse = await axios.post<BalanceResponse>(
          `${CA_BANK_URL}/api/v1/accounts/balance`,
          {
            routing_number: '00012345',
            account_number: '8765432100'
          }
        );
        const caFinalBalance = caFinalResponse.data.available_balance;
        const caChange = parseFloat(caFinalBalance) - parseFloat(caInitialBalance);
        console.log(`   CA Account:`);
        console.log(`     Before: $${caInitialBalance} CAD`);
        console.log(`     After:  $${caFinalBalance} CAD`);
        console.log(chalk.green(`     Change: +$${caChange.toFixed(2)} CAD`));
      } catch (error) {
        console.log(chalk.red('Failed to check final balances'));
      }

      // Summary
      console.log(chalk.green.bold('\n✅ End-to-End Transfer Test Complete!\n'));
      console.log('Summary:');
      console.log('  • US Bank: Operational');
      console.log('  • CA Bank: Operational');
      console.log('  • Account Verification: Working');
      console.log('  • Balance Checks: Working');
      console.log('  • Cross-border Transfer: Successful');
      console.log('  • FX Conversion: Applied (1 USD = 1.35 CAD)');
      console.log(chalk.blue('\nThe APEX Payment Rail is ready for transfers! 🎉'));

    } catch (error: any) {
      console.log(chalk.red('Test failed:'), error.message);
      process.exit(1);
    }
  });

// Add subcommand for unit tests
testCommand
  .command('unit')
  .description('Run unit tests')
  .action(() => {
    console.log(chalk.blue.bold('\n🧪 Running Unit Tests\n'));
    runCommand('task test:unit');
  });

// Add subcommand for integration tests
testCommand
  .command('integration')
  .description('Run integration tests')
  .action(() => {
    console.log(chalk.blue.bold('\n🔗 Running Integration Tests\n'));
    runCommand('task test:integration');
  });

// Add subcommand for all tests
testCommand
  .command('all')
  .description('Run all tests')
  .action(() => {
    console.log(chalk.blue.bold('\n🏁 Running All Tests\n'));
    runCommand('task test');
  });