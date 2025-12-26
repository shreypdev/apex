import { Command } from 'commander';
import chalk from 'chalk';
import ora from 'ora';
import prompts from 'prompts';
import { runCommand } from '../utils/shell.js';

export const dbCommand = new Command('db')
  .description('Database management commands');

// Connect to database
dbCommand
  .command('connect')
  .alias('shell')
  .description('Connect to PostgreSQL database')
  .option('-d, --database <name>', 'Database name', 'apex_orchestrator')
  .action((options) => {
    console.log(chalk.cyan(`🗄️  Connecting to database: ${options.database}\n`));
    runCommand(`task db:connect DATABASE=${options.database}`);
  });

// Run migrations
dbCommand
  .command('migrate')
  .description('Run database migrations')
  .option('-s, --service <name>', 'Service to migrate', 'all')
  .action((options) => {
    const spinner = ora(`Running migrations for ${options.service}...`).start();

    let command = 'task db:migrate';
    if (options.service !== 'all') {
      command += ` SERVICE=${options.service}`;
    }

    const result = runCommand(command, false);
    if (result.success) {
      spinner.succeed('Migrations completed successfully');
    } else {
      spinner.fail('Migration failed');
      console.log(chalk.red(result.output));
      process.exit(1);
    }
  });

// Seed database
dbCommand
  .command('seed')
  .description('Seed database with test data')
  .option('-s, --service <name>', 'Service to seed', 'all')
  .action((options) => {
    const spinner = ora(`Seeding database for ${options.service}...`).start();

    let command = 'task db:seed';
    if (options.service !== 'all') {
      command += ` SERVICE=${options.service}`;
    }

    const result = runCommand(command, false);
    if (result.success) {
      spinner.succeed('Database seeded successfully');
    } else {
      spinner.fail('Seeding failed');
      console.log(chalk.red(result.output));
      process.exit(1);
    }
  });

// Reset database
dbCommand
  .command('reset')
  .description('Reset database (drop and recreate)')
  .option('-s, --service <name>', 'Service database to reset', 'all')
  .option('-f, --force', 'Skip confirmation')
  .action(async (options) => {
    if (!options.force) {
      const response = await prompts({
        type: 'confirm',
        name: 'confirm',
        message: chalk.yellow(`⚠️  This will delete all data in ${options.service} database(s). Are you sure?`),
        initial: false
      });

      if (!response.confirm) {
        console.log(chalk.gray('Operation cancelled'));
        return;
      }
    }

    const spinner = ora(`Resetting database for ${options.service}...`).start();

    let command = 'task db:reset';
    if (options.service !== 'all') {
      command += ` SERVICE=${options.service}`;
    }

    const result = runCommand(command, false);
    if (result.success) {
      spinner.succeed('Database reset successfully');
    } else {
      spinner.fail('Reset failed');
      console.log(chalk.red(result.output));
      process.exit(1);
    }
  });

// Backup database
dbCommand
  .command('backup')
  .description('Backup database')
  .option('-d, --database <name>', 'Database to backup', 'all')
  .option('-o, --output <path>', 'Output directory', './backups')
  .action((options) => {
    const spinner = ora(`Backing up ${options.database} database...`).start();
    const timestamp = new Date().toISOString().replace(/[:.]/g, '-');
    const filename = `${options.output}/apex_${options.database}_${timestamp}.sql`;

    let command = `task db:backup OUTPUT=${filename}`;
    if (options.database !== 'all') {
      command += ` DATABASE=${options.database}`;
    }

    const result = runCommand(command, false);
    if (result.success) {
      spinner.succeed(`Database backed up to ${filename}`);
    } else {
      spinner.fail('Backup failed');
      console.log(chalk.red(result.output));
      process.exit(1);
    }
  });

// Restore database
dbCommand
  .command('restore')
  .description('Restore database from backup')
  .argument('<file>', 'Backup file to restore')
  .option('-d, --database <name>', 'Database to restore to')
  .option('-f, --force', 'Skip confirmation')
  .action(async (file, options) => {
    if (!options.force) {
      const response = await prompts({
        type: 'confirm',
        name: 'confirm',
        message: chalk.yellow(`⚠️  This will overwrite the ${options.database} database. Are you sure?`),
        initial: false
      });

      if (!response.confirm) {
        console.log(chalk.gray('Operation cancelled'));
        return;
      }
    }

    const spinner = ora(`Restoring database from ${file}...`).start();

    const command = `task db:restore FILE=${file} DATABASE=${options.database}`;
    const result = runCommand(command, false);

    if (result.success) {
      spinner.succeed('Database restored successfully');
    } else {
      spinner.fail('Restore failed');
      console.log(chalk.red(result.output));
      process.exit(1);
    }
  });

// Show database info
dbCommand
  .command('info')
  .description('Show database information')
  .action(() => {
    console.log(chalk.blue.bold('\n🗄️  APEX Database Information\n'));

    const databases = [
      { name: 'apex_orchestrator', description: 'Payment orchestration data' },
      { name: 'apex_ledger', description: 'Transaction ledger' },
      { name: 'apex_treasury', description: 'Treasury management' },
      { name: 'apex_fx', description: 'Foreign exchange rates' },
      { name: 'apex_compliance', description: 'Compliance and AML data' },
      { name: 'apex_us_bank', description: 'US bank simulator data' },
      { name: 'apex_ca_bank', description: 'CA bank simulator data' }
    ];

    console.log(chalk.bold('Database             Description'));
    console.log('─'.repeat(50));

    databases.forEach(db => {
      const nameStr = db.name.padEnd(20);
      console.log(`${nameStr} ${db.description}`);
    });

    console.log('\n' + chalk.cyan('Connection details:'));
    console.log('  Host: localhost');
    console.log('  Port: 5432');
    console.log('  User: apex_user');
    console.log('  Password: apex_password');
  });

// Execute SQL
dbCommand
  .command('exec')
  .description('Execute SQL query')
  .argument('<query>', 'SQL query to execute')
  .option('-d, --database <name>', 'Database name', 'apex_orchestrator')
  .action((query, options) => {
    console.log(chalk.cyan(`🔍 Executing query on ${options.database}...\n`));

    const command = `docker compose exec -T postgres psql -U apex_user -d ${options.database} -c "${query}"`;
    runCommand(command);
  });