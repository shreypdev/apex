#!/usr/bin/env node
import { Command } from 'commander';
import chalk from 'chalk';
import { setupCommand } from './commands/setup.js';
import { healthCommand } from './commands/health.js';
import { testCommand } from './commands/test.js';
import { servicesCommand } from './commands/services.js';
import { dbCommand } from './commands/db.js';
import { interactiveHelpCommand, quickHelpCommand } from './commands/interactive-help.js';
import { transferCommand, quickTransferCommand } from './commands/transfer.js';

const program = new Command();

program
  .name('apex')
  .description('APEX Payment Rail CLI')
  .version('1.0.0');

// Add commands
program.addCommand(setupCommand);
program.addCommand(healthCommand);
program.addCommand(testCommand);
program.addCommand(servicesCommand);
program.addCommand(dbCommand);

// Interactive transfer with subcommands
transferCommand.addCommand(quickTransferCommand);
program.addCommand(transferCommand);

// Override the default help command with interactive help
program
  .command('help')
  .description('Interactive help system')
  .action(async () => {
    const { interactiveHelpCommand } = await import('./commands/interactive-help.js');
    await interactiveHelpCommand.parseAsync(process.argv.slice(0, 2));
  });

// Show help if no command provided
if (!process.argv.slice(2).length) {
  console.log(chalk.blue.bold('\n🚀 APEX Payment Rail CLI\n'));
  console.log(chalk.yellow('Quick Start:'));
  console.log('  apex setup           - Setup development environment');
  console.log('  apex health          - Check service health');
  console.log('  apex transfer        - Interactive cross-border transfer');
  console.log('  apex test transfer   - Run automated test transfer');
  console.log('');
  console.log(chalk.cyan('  apex help            - Interactive help system'));
  console.log(chalk.gray('  apex --help          - Show all commands'));
  console.log('');
}

// Parse arguments
program.parse(process.argv);