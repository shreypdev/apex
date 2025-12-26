import { Command } from 'commander';
import chalk from 'chalk';
import ora from 'ora';
import axios from 'axios';
import { table } from 'table';

interface Service {
  name: string;
  url: string;
  healthEndpoint: string;
  port: number;
  required: boolean;
}

interface HealthResult {
  name: string;
  status: 'healthy' | 'unhealthy' | 'down';
  responseTime?: number;
  details?: any;
  error?: string;
}

const services: Service[] = [
  // Core Services
  { name: 'Orchestrator', url: 'http://localhost:8090', healthEndpoint: '/api/v1/health', port: 8090, required: false },
  { name: 'Ledger', url: 'http://localhost:8091', healthEndpoint: '/api/v1/health', port: 8091, required: false },
  { name: 'Treasury', url: 'http://localhost:8092', healthEndpoint: '/api/v1/health', port: 8092, required: false },
  { name: 'FX', url: 'http://localhost:8093', healthEndpoint: '/api/v1/health', port: 8093, required: false },
  { name: 'Compliance', url: 'http://localhost:8094', healthEndpoint: '/api/v1/health', port: 8094, required: false },
  // Fake Banks (required for testing)
  { name: 'US Bank', url: 'http://localhost:8181', healthEndpoint: '/api/v1/health', port: 8181, required: true },
  { name: 'CA Bank', url: 'http://localhost:8182', healthEndpoint: '/api/v1/health', port: 8182, required: true },
  // Monitoring
  { name: 'Grafana', url: 'http://localhost:3000', healthEndpoint: '/api/health', port: 3000, required: false },
  { name: 'Jaeger', url: 'http://localhost:16686', healthEndpoint: '/', port: 16686, required: false },
  { name: 'Kafka UI', url: 'http://localhost:8085', healthEndpoint: '/', port: 8085, required: false },
];

export const healthCommand = new Command('health')
  .description('Check health of all services')
  .option('-w, --watch', 'Continuously monitor services')
  .option('-i, --interval <seconds>', 'Watch interval in seconds', '5')
  .option('-j, --json', 'Output as JSON')
  .action(async (options) => {
    if (options.watch) {
      await watchHealth(parseInt(options.interval));
    } else {
      const results = await checkAllServices();

      if (options.json) {
        console.log(JSON.stringify(results, null, 2));
      } else {
        displayResults(results);
      }

      const allHealthy = results.every(r => r.status === 'healthy' || !services.find(s => s.name === r.name)?.required);
      process.exit(allHealthy ? 0 : 1);
    }
  });

async function checkService(service: Service): Promise<HealthResult> {
  const startTime = Date.now();

  try {
    const response = await axios.get(`${service.url}${service.healthEndpoint}`, {
      timeout: 2000,
      validateStatus: () => true
    });

    const responseTime = Date.now() - startTime;

    if (response.status === 200) {
      return {
        name: service.name,
        status: 'healthy',
        responseTime,
        details: response.data
      };
    } else {
      return {
        name: service.name,
        status: 'unhealthy',
        responseTime,
        error: `HTTP ${response.status}`
      };
    }
  } catch (error: any) {
    return {
      name: service.name,
      status: 'down',
      error: error.code === 'ECONNREFUSED' ? 'Connection refused' : error.message
    };
  }
}

async function checkAllServices(): Promise<HealthResult[]> {
  const spinner = ora('Checking services...').start();

  const results = await Promise.all(
    services.map(service => checkService(service))
  );

  spinner.stop();
  return results;
}

function displayResults(results: HealthResult[]): void {
  console.log(chalk.blue.bold('\n🏥 APEX Service Health Check\n'));

  const tableData = [
    [
      chalk.bold('Service'),
      chalk.bold('Status'),
      chalk.bold('Response Time'),
      chalk.bold('Details')
    ]
  ];

  let requiredHealthy = true;
  let optionalHealthy = 0;
  let optionalTotal = 0;

  for (const result of results) {
    const service = services.find(s => s.name === result.name);
    const isRequired = service?.required || false;

    let statusDisplay: string;
    let statusIcon: string;

    switch (result.status) {
      case 'healthy':
        statusIcon = '✅';
        statusDisplay = chalk.green('Healthy');
        break;
      case 'unhealthy':
        statusIcon = '⚠️';
        statusDisplay = chalk.yellow('Unhealthy');
        if (isRequired) requiredHealthy = false;
        break;
      case 'down':
        statusIcon = '❌';
        statusDisplay = chalk.red('Down');
        if (isRequired) requiredHealthy = false;
        break;
    }

    const nameDisplay = isRequired
      ? chalk.bold(result.name) + chalk.red(' *')
      : result.name;

    const responseTimeDisplay = result.responseTime
      ? `${result.responseTime}ms`
      : '-';

    const detailsDisplay = result.error
      ? chalk.red(result.error)
      : result.details?.status || '-';

    tableData.push([
      `${statusIcon} ${nameDisplay}`,
      statusDisplay,
      responseTimeDisplay,
      detailsDisplay
    ]);

    if (!isRequired) {
      optionalTotal++;
      if (result.status === 'healthy') optionalHealthy++;
    }
  }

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
    }
  }));

  console.log(chalk.red('* Required service\n'));

  if (requiredHealthy) {
    console.log(chalk.green.bold('✅ All required services are healthy!\n'));
  } else {
    console.log(chalk.red.bold('❌ Some required services are not healthy!\n'));
  }

  if (optionalTotal > 0) {
    console.log(chalk.cyan(`📊 Optional services: ${optionalHealthy}/${optionalTotal} healthy\n`));
  }
}

async function watchHealth(interval: number): Promise<void> {
  console.log(chalk.cyan(`👀 Monitoring services every ${interval} seconds (Press Ctrl+C to stop)\n`));

  const monitor = async () => {
    console.clear();
    const results = await checkAllServices();
    displayResults(results);
  };

  await monitor();
  setInterval(monitor, interval * 1000);
}