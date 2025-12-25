import { Command } from 'commander';
import chalk from 'chalk';
import ora from 'ora';
import { execSync } from 'child_process';
import prompts from 'prompts';
import { checkCommand, runCommand } from '../utils/shell.js';

export const setupCommand = new Command('setup')
  .description('Setup APEX development environment')
  .option('--skip-checks', 'Skip prerequisite checks')
  .action(async (options) => {
    console.log(chalk.blue.bold('\n🚀 APEX Payment Rail - Setup\n'));

    if (!options.skipChecks) {
      await checkPrerequisites();
    }

    await startServices();
    await runHealthCheck();

    console.log(chalk.green.bold('\n✅ Setup Complete!\n'));
    printNextSteps();
  });

async function checkPrerequisites(): Promise<void> {
  const spinner = ora('Checking prerequisites...').start();

  const prerequisites = [
    { name: 'Docker', command: 'docker', required: true },
    { name: 'Task', command: 'task', required: true },
    { name: 'jq', command: 'jq', required: false },
    { name: 'AWS CLI', command: 'aws', required: false }
  ];

  const missing: string[] = [];

  for (const prereq of prerequisites) {
    if (!checkCommand(prereq.command)) {
      if (prereq.required) {
        missing.push(prereq.name);
      } else {
        console.log(chalk.yellow(`\n⚠️  ${prereq.name} is not installed (optional)`));
      }
    }
  }

  spinner.stop();

  if (missing.length > 0) {
    console.log(chalk.red('\n❌ Missing required prerequisites:'));
    missing.forEach(item => console.log(`  - ${item}`));

    if (process.platform === 'darwin') {
      const response = await prompts({
        type: 'confirm',
        name: 'install',
        message: 'Would you like to install missing prerequisites?',
        initial: true
      });

      if (response.install) {
        await installPrerequisites(missing);
      } else {
        process.exit(1);
      }
    } else {
      console.log(chalk.yellow('\nPlease install the missing prerequisites manually.'));
      process.exit(1);
    }
  }

  // Check if Docker is running
  const dockerSpinner = ora('Checking Docker...').start();
  const dockerRunning = runCommand('docker info', false);

  if (!dockerRunning.success) {
    dockerSpinner.fail('Docker is not running');
    console.log(chalk.red('Please start Docker Desktop and try again.'));
    process.exit(1);
  }

  dockerSpinner.succeed('Docker is running');
}

async function installPrerequisites(missing: string[]): Promise<void> {
  const spinner = ora('Installing prerequisites...').start();

  const installMap: Record<string, string> = {
    'Task': 'brew install go-task',
    'jq': 'brew install jq',
    'AWS CLI': 'brew install awscli'
  };

  for (const item of missing) {
    if (installMap[item]) {
      spinner.text = `Installing ${item}...`;
      const result = runCommand(installMap[item]);
      if (!result.success) {
        spinner.fail(`Failed to install ${item}`);
        console.log(chalk.red(result.output));
        process.exit(1);
      }
    }
  }

  spinner.succeed('Prerequisites installed');
}

async function startServices(): Promise<void> {
  const spinner = ora('Starting services...').start();

  const result = runCommand('task up');
  if (!result.success) {
    spinner.fail('Failed to start services');
    console.log(chalk.red(result.output));
    process.exit(1);
  }

  spinner.succeed('Services started');
}

async function runHealthCheck(): Promise<void> {
  const spinner = ora('Running health check...').start();

  // Wait a bit for services to stabilize
  await new Promise(resolve => setTimeout(resolve, 5000));

  const result = runCommand('task test:health');
  if (!result.success) {
    spinner.warn('Some services may not be healthy');
  } else {
    spinner.succeed('All services healthy');
  }
}

function printNextSteps(): void {
  console.log(chalk.cyan('\n📚 Quick Start Guide:'));
  console.log('  • Check health:    ' + chalk.white('apex health'));
  console.log('  • Run tests:       ' + chalk.white('apex test'));
  console.log('  • View services:   ' + chalk.white('apex services list'));
  console.log('  • Stop services:   ' + chalk.white('apex services down'));
  console.log('  • View logs:       ' + chalk.white('apex services logs'));
  console.log('\n📖 Full documentation: README.md');
  console.log(chalk.blue('\nHappy coding! 🎉'));
}