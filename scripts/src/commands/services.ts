import { Command } from 'commander';
import chalk from 'chalk';
import ora from 'ora';
import { runCommand } from '../utils/shell.js';

export const servicesCommand = new Command('services')
  .description('Manage APEX services');

// Start services
servicesCommand
  .command('up')
  .description('Start all services')
  .option('-d, --detached', 'Run in detached mode')
  .option('-b, --build', 'Build images before starting')
  .action((options) => {
    const spinner = ora('Starting services...').start();

    let command = 'task up';
    if (options.build) {
      command = 'task build && task up';
    }

    const result = runCommand(command);
    if (result.success) {
      spinner.succeed('Services started successfully');
      console.log(chalk.cyan('\n💡 Tip: Run "apex health" to check service status'));
    } else {
      spinner.fail('Failed to start services');
      process.exit(1);
    }
  });

// Stop services
servicesCommand
  .command('down')
  .description('Stop all services')
  .option('-v, --volumes', 'Remove volumes')
  .action((options) => {
    const spinner = ora('Stopping services...').start();

    const result = runCommand('task down');
    if (result.success) {
      spinner.succeed('Services stopped successfully');
    } else {
      spinner.fail('Failed to stop services');
      process.exit(1);
    }
  });

// Restart services
servicesCommand
  .command('restart')
  .description('Restart all services')
  .argument('[service]', 'Specific service to restart')
  .action((service) => {
    if (service) {
      const spinner = ora(`Restarting ${service}...`).start();
      const result = runCommand(`task restart SERVICE=${service}`);
      if (result.success) {
        spinner.succeed(`${service} restarted successfully`);
      } else {
        spinner.fail(`Failed to restart ${service}`);
        process.exit(1);
      }
    } else {
      const spinner = ora('Restarting all services...').start();
      const result = runCommand('task restart');
      if (result.success) {
        spinner.succeed('All services restarted successfully');
      } else {
        spinner.fail('Failed to restart services');
        process.exit(1);
      }
    }
  });

// View logs
servicesCommand
  .command('logs')
  .description('View service logs')
  .argument('[service]', 'Specific service to view logs for')
  .option('-f, --follow', 'Follow log output')
  .option('-n, --tail <lines>', 'Number of lines to show from the end', '50')
  .action((service, options) => {
    let command = 'task logs';

    if (service) {
      command += ` SERVICE=${service}`;
    }

    if (options.follow) {
      command += ' FOLLOW=-f';
    }

    if (options.tail) {
      command += ` TAIL="--tail ${options.tail}"`;
    }

    console.log(chalk.cyan(`📋 Viewing logs${service ? ` for ${service}` : ''}...\n`));
    runCommand(command);
  });

// List services
servicesCommand
  .command('list')
  .alias('ls')
  .description('List all services and their status')
  .action(() => {
    console.log(chalk.blue.bold('\n📦 APEX Services\n'));

    const services = [
      { name: 'PostgreSQL', port: '5432', description: 'Primary database' },
      { name: 'Redis', port: '6379', description: 'Cache & idempotency' },
      { name: 'US Bank (Chase)', port: '8181', description: 'US bank simulator' },
      { name: 'CA Bank (TD)', port: '8182', description: 'CA bank simulator' },
      { name: 'Orchestrator', port: '8090', description: 'Payment orchestration' },
      { name: 'Ledger', port: '8091', description: 'Transaction ledger' },
      { name: 'LocalStack', port: '4566', description: 'AWS services mock' },
      { name: 'Jaeger', port: '16686', description: 'Distributed tracing' },
      { name: 'Grafana', port: '3000', description: 'Metrics dashboard' },
      { name: 'Prometheus', port: '9090', description: 'Metrics collection' }
    ];

    console.log(chalk.bold('Service              Port    Description'));
    console.log('─'.repeat(55));

    services.forEach(service => {
      const nameStr = service.name.padEnd(20);
      const portStr = service.port.padEnd(7);
      console.log(`${nameStr} ${portStr} ${service.description}`);
    });

    console.log('\n' + chalk.cyan('Run "apex health" to check service health status'));
  });

// Build services
servicesCommand
  .command('build')
  .description('Build service images')
  .argument('[service]', 'Specific service to build')
  .option('--no-cache', 'Build without cache')
  .action((service, options) => {
    const spinner = ora(`Building ${service || 'all services'}...`).start();

    let command = 'task build';
    if (service) {
      command += ` SERVICE=${service}`;
    }
    if (options.noCache) {
      command += ' NO_CACHE=--no-cache';
    }

    const result = runCommand(command);
    if (result.success) {
      spinner.succeed(`${service || 'All services'} built successfully`);
    } else {
      spinner.fail('Build failed');
      process.exit(1);
    }
  });

// Clean services
servicesCommand
  .command('clean')
  .description('Clean up containers, volumes, and networks')
  .option('--volumes', 'Also remove volumes')
  .option('--all', 'Remove all Docker resources')
  .action((options) => {
    const spinner = ora('Cleaning up...').start();

    let command = 'task clean';
    if (options.all) {
      command = 'task clean:all';
    }

    const result = runCommand(command);
    if (result.success) {
      spinner.succeed('Cleanup completed');
    } else {
      spinner.fail('Cleanup failed');
      process.exit(1);
    }
  });

// Execute command in service
servicesCommand
  .command('exec')
  .description('Execute command in a service container')
  .argument('<service>', 'Service name')
  .argument('<command...>', 'Command to execute')
  .action((service, command) => {
    console.log(chalk.cyan(`🖥️  Executing in ${service}...\n`));
    runCommand(`docker compose exec ${service} ${command.join(' ')}`);
  });