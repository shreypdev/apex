import { Command } from 'commander';
import inquirer from 'inquirer';
import chalk from 'chalk';
import { table } from 'table';

interface HelpTopic {
  name: string;
  description: string;
  commands?: CommandInfo[];
  content?: string;
  examples?: Example[];
}

interface CommandInfo {
  command: string;
  description: string;
  options?: string[];
  examples?: string[];
}

interface Example {
  title: string;
  command: string;
  description: string;
}

const helpTopics: HelpTopic[] = [
  {
    name: '🚀 Getting Started',
    description: 'Learn how to set up and use APEX',
    content: `
${chalk.blue.bold('Welcome to APEX Payment Rail!')}

APEX is a modern payment infrastructure for instant cross-border USD/CAD transfers.

${chalk.yellow('Prerequisites:')}
  • Docker Desktop (4.0+)
  • Node.js (18+)
  • Task (brew install go-task)

${chalk.yellow('Quick Setup:')}
  1. Install the CLI: ${chalk.cyan('cd scripts && npm install && npm link')}
  2. Setup environment: ${chalk.cyan('apex setup')}
  3. Run a test transfer: ${chalk.cyan('apex test transfer')}

${chalk.yellow('Key Features:')}
  • Instant cross-border payments (< 10 seconds)
  • USD/CAD support with transparent FX
  • Built for banks, fintechs, and platforms
  • 99.95% uptime architecture
    `,
    examples: [
      {
        title: 'First Time Setup',
        command: 'apex setup',
        description: 'Checks prerequisites, starts services, and verifies health'
      },
      {
        title: 'Quick Health Check',
        command: 'apex health',
        description: 'Shows the status of all services'
      }
    ]
  },
  {
    name: '💳 Transfer Operations',
    description: 'Learn about payment transfers',
    commands: [
      {
        command: 'apex test transfer',
        description: 'Run end-to-end transfer test',
        options: [
          '-v, --verbose - Show detailed output',
          '-a, --amount <amount> - Transfer amount (default: 1000.00)',
          '--skip-verification - Skip account verification'
        ],
        examples: [
          'apex test transfer',
          'apex test transfer --amount 500',
          'apex test transfer --verbose'
        ]
      }
    ],
    content: `
${chalk.blue.bold('Transfer Flow:')}

1. ${chalk.yellow('Account Verification')} - Verify sender and receiver accounts
2. ${chalk.yellow('Balance Check')} - Ensure sufficient funds
3. ${chalk.yellow('Debit')} - Deduct from sender (US account)
4. ${chalk.yellow('FX Conversion')} - Apply exchange rate (1 USD = 1.35 CAD)
5. ${chalk.yellow('Credit')} - Add to receiver (CA account)

${chalk.green('Transfer Features:')}
  • Idempotency support (no duplicate transfers)
  • Real-time balance updates
  • Transparent FX rates
  • Complete audit trail
    `
  },
  {
    name: '🏗️ Service Management',
    description: 'Manage APEX services',
    commands: [
      {
        command: 'apex services up',
        description: 'Start all services',
        options: ['-d, --detached - Run in background', '-b, --build - Build before starting'],
        examples: ['apex services up', 'apex services up --build']
      },
      {
        command: 'apex services down',
        description: 'Stop all services',
        options: ['-v, --volumes - Remove volumes'],
        examples: ['apex services down', 'apex services down --volumes']
      },
      {
        command: 'apex services restart [service]',
        description: 'Restart services',
        examples: ['apex services restart', 'apex services restart fake-bank-us']
      },
      {
        command: 'apex services logs [service]',
        description: 'View service logs',
        options: ['-f, --follow - Follow log output', '-n, --tail <lines> - Number of lines'],
        examples: ['apex services logs', 'apex services logs fake-bank-us --tail 50']
      },
      {
        command: 'apex services list',
        description: 'List all services with ports',
        examples: ['apex services list']
      },
      {
        command: 'apex services build [service]',
        description: 'Build service images',
        options: ['--no-cache - Build without cache'],
        examples: ['apex services build', 'apex services build fake-bank-us --no-cache']
      }
    ]
  },
  {
    name: '🗄️ Database Operations',
    description: 'Database management commands',
    commands: [
      {
        command: 'apex db connect',
        description: 'Connect to PostgreSQL',
        options: ['-d, --database <name> - Database name'],
        examples: ['apex db connect', 'apex db connect -d apex_ledger']
      },
      {
        command: 'apex db migrate',
        description: 'Run migrations',
        options: ['-s, --service <name> - Service to migrate'],
        examples: ['apex db migrate', 'apex db migrate -s orchestrator']
      },
      {
        command: 'apex db seed',
        description: 'Seed test data',
        examples: ['apex db seed']
      },
      {
        command: 'apex db reset',
        description: 'Reset database',
        options: ['-f, --force - Skip confirmation'],
        examples: ['apex db reset', 'apex db reset --force']
      },
      {
        command: 'apex db backup',
        description: 'Backup database',
        options: ['-o, --output <path> - Output directory'],
        examples: ['apex db backup', 'apex db backup -o ./backups']
      }
    ]
  },
  {
    name: '🏥 Health Monitoring',
    description: 'Monitor service health',
    commands: [
      {
        command: 'apex health',
        description: 'Check service health',
        options: [
          '-w, --watch - Continuous monitoring',
          '-i, --interval <seconds> - Watch interval',
          '-j, --json - Output as JSON'
        ],
        examples: [
          'apex health',
          'apex health --watch',
          'apex health --watch --interval 5',
          'apex health --json'
        ]
      }
    ],
    content: `
${chalk.blue.bold('Health Monitoring:')}

The health command checks the status of all APEX services:

${chalk.yellow('Required Services:')}
  • US Bank (Port 8181) - Chase simulator
  • CA Bank (Port 8182) - TD simulator

${chalk.yellow('Optional Services:')}
  • Orchestrator (Port 8090) - Payment orchestration
  • Grafana (Port 3000) - Metrics dashboard
  • Jaeger (Port 16686) - Distributed tracing

${chalk.green('Health Status Indicators:')}
  ✅ Healthy - Service is operational
  ⚠️ Unhealthy - Service is running but not responding correctly
  ❌ Down - Service is not reachable
    `
  },
  {
    name: '🏛️ Architecture',
    description: 'Learn about APEX architecture',
    content: `
${chalk.blue.bold('APEX Architecture Overview')}

${chalk.yellow('Core Services:')}
  • ${chalk.cyan('Payment Orchestrator')} - Manages payment workflows
  • ${chalk.cyan('Ledger Service')} - Maintains transaction records
  • ${chalk.cyan('Treasury Service')} - Handles liquidity management
  • ${chalk.cyan('FX Service')} - Foreign exchange operations
  • ${chalk.cyan('Compliance Service')} - KYB/AML/Sanctions screening

${chalk.yellow('Infrastructure:')}
  • ${chalk.cyan('PostgreSQL')} - Primary database
  • ${chalk.cyan('Redis')} - Caching & idempotency
  • ${chalk.cyan('Kafka')} - Event streaming
  • ${chalk.cyan('Kong')} - API Gateway
  • ${chalk.cyan('LocalStack')} - AWS services mock

${chalk.yellow('Monitoring:')}
  • ${chalk.cyan('Grafana')} - Metrics dashboard
  • ${chalk.cyan('Prometheus')} - Metrics collection
  • ${chalk.cyan('Jaeger')} - Distributed tracing

${chalk.yellow('Development:')}
  • ${chalk.cyan('Fake Banks')} - US/CA bank simulators
  • ${chalk.cyan('WireMock')} - API mocking
  • ${chalk.cyan('MailHog')} - Email testing
    `
  },
  {
    name: '🛠️ Troubleshooting',
    description: 'Common issues and solutions',
    content: `
${chalk.blue.bold('Common Issues & Solutions')}

${chalk.red('Issue:')} Services won't start
${chalk.green('Solution:')}
  1. Check Docker is running: ${chalk.cyan('docker info')}
  2. Clean up resources: ${chalk.cyan('apex services clean')}
  3. Restart Docker Desktop
  4. Try again: ${chalk.cyan('apex services up')}

${chalk.red('Issue:')} Transfer test fails
${chalk.green('Solution:')}
  1. Check service health: ${chalk.cyan('apex health')}
  2. Check logs: ${chalk.cyan('apex services logs fake-bank-us')}
  3. Reset database: ${chalk.cyan('apex db reset')}
  4. Restart services: ${chalk.cyan('apex services restart')}

${chalk.red('Issue:')} Database connection errors
${chalk.green('Solution:')}
  1. Check PostgreSQL is running: ${chalk.cyan('docker ps | grep postgres')}
  2. Verify credentials in docker-compose.yml
  3. Reset database: ${chalk.cyan('apex db reset --force')}

${chalk.red('Issue:')} Port conflicts
${chalk.green('Solution:')}
  1. Check what's using the port: ${chalk.cyan('lsof -i :PORT')}
  2. Stop conflicting service
  3. Or change port in docker-compose.yml

${chalk.yellow('Need more help?')}
  • Check logs: ${chalk.cyan('apex services logs [service]')}
  • View README: ${chalk.cyan('cat README.md')}
  • GitHub Issues: https://github.com/apex/issues
    `
  },
  {
    name: '⌨️ Keyboard Shortcuts',
    description: 'CLI tips and shortcuts',
    content: `
${chalk.blue.bold('CLI Tips & Shortcuts')}

${chalk.yellow('Navigation:')}
  • ${chalk.cyan('↑/↓')} - Navigate menus
  • ${chalk.cyan('Enter')} - Select option
  • ${chalk.cyan('Ctrl+C')} - Exit/Cancel
  • ${chalk.cyan('q')} - Quit interactive mode

${chalk.yellow('Useful Aliases:')}
Add these to your ~/.bashrc or ~/.zshrc:

  ${chalk.gray('# APEX shortcuts')}
  ${chalk.cyan('alias aup="apex services up"')}
  ${chalk.cyan('alias adown="apex services down"')}
  ${chalk.cyan('alias ahealth="apex health"')}
  ${chalk.cyan('alias atest="apex test transfer"')}
  ${chalk.cyan('alias alogs="apex services logs"')}

${chalk.yellow('Pro Tips:')}
  • Use ${chalk.cyan('apex health --watch')} for continuous monitoring
  • Add ${chalk.cyan('--json')} to commands for scripting
  • Use ${chalk.cyan('tab')} for command completion
  • Check ${chalk.cyan('apex [command] --help')} for options
    `
  }
];

async function showCommandDetails(command: CommandInfo): Promise<void> {
  console.clear();
  console.log(chalk.blue.bold(`\n📘 Command: ${command.command}\n`));
  console.log(chalk.white(command.description));

  if (command.options && command.options.length > 0) {
    console.log(chalk.yellow('\nOptions:'));
    command.options.forEach(opt => {
      console.log(`  ${opt}`);
    });
  }

  if (command.examples && command.examples.length > 0) {
    console.log(chalk.yellow('\nExamples:'));
    command.examples.forEach(ex => {
      console.log(`  ${chalk.cyan(ex)}`);
    });
  }

  console.log('\n' + chalk.gray('Press Enter to go back...'));
  await inquirer.prompt([{
    type: 'input',
    name: 'continue',
    message: ''
  }]);
}

async function showTopicDetails(topic: HelpTopic): Promise<void> {
  while (true) {
    console.clear();
    console.log(chalk.blue.bold(`\n${topic.name}\n`));

    if (topic.content) {
      console.log(topic.content);
    }

    const choices: any[] = [];

    if (topic.commands) {
      topic.commands.forEach(cmd => {
        choices.push({
          name: `${chalk.cyan(cmd.command.padEnd(30))} ${chalk.gray(cmd.description)}`,
          value: cmd
        });
      });
    }

    if (topic.examples && topic.examples.length > 0) {
      console.log(chalk.yellow('\nExamples:'));
      const exampleData = topic.examples.map(ex => [
        chalk.cyan(ex.command),
        ex.description
      ]);
      console.log(table(exampleData, {
        border: {
          topBody: '─',
          topJoin: '┬',
          topLeft: '┌',
          topRight: '┐',
          bottomBody: '─',
          bottomJoin: '┴',
          bottomLeft: '└',
          bottomRight: '┘',
          bodyLeft: '│',
          bodyRight: '│',
          bodyJoin: '│',
          joinBody: '─',
          joinLeft: '├',
          joinRight: '┤',
          joinJoin: '┼'
        }
      }));
    }

    if (choices.length === 0) {
      console.log('\n' + chalk.gray('Press Enter to go back...'));
      await inquirer.prompt([{
        type: 'input',
        name: 'continue',
        message: ''
      }]);
      break;
    }

    choices.push(new inquirer.Separator());
    choices.push({ name: chalk.gray('← Back to main menu'), value: 'back' });

    const { selected } = await inquirer.prompt([{
      type: 'list',
      name: 'selected',
      message: 'Select a command for more details:',
      choices,
      pageSize: 15
    }]);

    if (selected === 'back') {
      break;
    } else if (selected && typeof selected === 'object') {
      await showCommandDetails(selected);
    }
  }
}

export const interactiveHelpCommand = new Command('help')
  .description('Interactive help system')
  .action(async () => {
    console.log(chalk.blue.bold(`
    ╔═══════════════════════════════════════╗
    ║                                       ║
    ║     🚀 APEX Payment Rail CLI          ║
    ║        Interactive Help System        ║
    ║                                       ║
    ╚═══════════════════════════════════════╝
    `));

    while (true) {
      const choices: any[] = helpTopics.map(topic => ({
        name: `${topic.name.padEnd(25)} ${chalk.gray(topic.description)}`,
        value: topic
      }));

      choices.push(new inquirer.Separator());
      choices.push({ name: chalk.red('Exit'), value: 'exit' });

      const { selectedTopic } = await inquirer.prompt([{
        type: 'list',
        name: 'selectedTopic',
        message: 'What would you like to learn about?',
        choices,
        pageSize: 12
      }]);

      if (selectedTopic === 'exit') {
        console.log(chalk.green('\n👋 Thanks for using APEX! Happy coding!\n'));
        break;
      }

      await showTopicDetails(selectedTopic as HelpTopic);
    }
  });

// Quick help command that shows a summary
export const quickHelpCommand = new Command('quick-help')
  .alias('qh')
  .description('Quick command reference')
  .action(() => {
    console.log(chalk.blue.bold('\n🚀 APEX Quick Reference\n'));

    const commands = [
      ['Setup & Health', ''],
      ['apex setup', 'Setup development environment'],
      ['apex health', 'Check service health'],
      ['apex health --watch', 'Monitor services continuously'],
      ['', ''],
      ['Services', ''],
      ['apex services up', 'Start all services'],
      ['apex services down', 'Stop all services'],
      ['apex services logs [service]', 'View logs'],
      ['apex services list', 'List all services'],
      ['', ''],
      ['Testing', ''],
      ['apex test transfer', 'Run transfer test'],
      ['apex test transfer --amount 500', 'Test with custom amount'],
      ['', ''],
      ['Database', ''],
      ['apex db connect', 'Connect to database'],
      ['apex db reset', 'Reset database'],
      ['', ''],
      ['Help', ''],
      ['apex ihelp', 'Interactive help (recommended!)'],
      ['apex --help', 'Show all commands'],
      ['apex [command] --help', 'Show command options']
    ];

    const tableData = commands.map(([cmd, desc]) => {
      if (cmd === '' && desc === '') {
        return ['', ''];
      } else if (desc === '') {
        return [chalk.yellow.bold(cmd), ''];
      } else {
        return [chalk.cyan(cmd), chalk.gray(desc)];
      }
    });

    console.log(table(tableData, {
      border: {
        topBody: '─',
        topJoin: '┬',
        topLeft: '┌',
        topRight: '┐',
        bottomBody: '─',
        bottomJoin: '┴',
        bottomLeft: '└',
        bottomRight: '┘',
        bodyLeft: '│',
        bodyRight: '│',
        bodyJoin: '│',
        joinBody: '─',
        joinLeft: '├',
        joinRight: '┤',
        joinJoin: '┼'
      },
      columns: {
        0: { width: 35 },
        1: { width: 40 }
      }
    }));

    console.log(chalk.blue('\n💡 Tip: Run "apex ihelp" for interactive help with examples!\n'));
  });