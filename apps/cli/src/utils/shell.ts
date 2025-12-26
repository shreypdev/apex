import { execSync } from 'child_process';
import chalk from 'chalk';

export interface CommandResult {
  success: boolean;
  output: string;
  exitCode?: number;
}

export function runCommand(command: string, showOutput: boolean = true): CommandResult {
  try {
    const output = execSync(command, {
      encoding: 'utf8',
      stdio: showOutput ? 'inherit' : 'pipe'
    });

    return {
      success: true,
      output: output?.toString() || '',
      exitCode: 0
    };
  } catch (error: any) {
    return {
      success: false,
      output: error.message || error.stdout?.toString() || '',
      exitCode: error.status || 1
    };
  }
}

export function checkCommand(command: string): boolean {
  try {
    execSync(`which ${command}`, { stdio: 'ignore' });
    return true;
  } catch {
    return false;
  }
}

export function getEnvVar(name: string, defaultValue?: string): string {
  const value = process.env[name];
  if (!value && !defaultValue) {
    console.log(chalk.red(`❌ Environment variable ${name} is not set`));
    process.exit(1);
  }
  return value || defaultValue || '';
}

export async function sleep(ms: number): Promise<void> {
  return new Promise(resolve => setTimeout(resolve, ms));
}