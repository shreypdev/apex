#!/usr/bin/env python3
"""
APEX Payment Rail - Setup Script
Installs prerequisites and sets up the development environment
"""

import subprocess
import sys
import platform
import shutil
from pathlib import Path
from typing import Tuple, Optional
import json
import time

class Colors:
    """ANSI color codes for terminal output"""
    GREEN = '\033[92m'
    YELLOW = '\033[93m'
    RED = '\033[91m'
    BLUE = '\033[94m'
    BOLD = '\033[1m'
    END = '\033[0m'

class Setup:
    def __init__(self):
        self.errors = []
        self.warnings = []

    def print_header(self):
        """Print welcome header"""
        print(f"{Colors.BLUE}{Colors.BOLD}")
        print("🚀 APEX Payment Rail - Setup")
        print("=" * 40)
        print(f"{Colors.END}")

    def check_command(self, command: str) -> bool:
        """Check if a command exists"""
        return shutil.which(command) is not None

    def run_command(self, command: str, check: bool = True) -> Tuple[bool, str]:
        """Run a shell command and return success status and output"""
        try:
            result = subprocess.run(
                command,
                shell=True,
                capture_output=True,
                text=True,
                check=check
            )
            return True, result.stdout
        except subprocess.CalledProcessError as e:
            return False, e.stderr

    def install_homebrew_package(self, package: str, formula: str = None) -> bool:
        """Install a package using Homebrew"""
        formula = formula or package
        print(f"  Installing {package}...")

        success, _ = self.run_command(f"brew install {formula}")
        if success:
            print(f"  {Colors.GREEN}✓{Colors.END} {package} installed")
            return True
        else:
            print(f"  {Colors.RED}✗{Colors.END} Failed to install {package}")
            return False

    def check_os(self) -> bool:
        """Check if running on supported OS"""
        system = platform.system()
        if system == "Darwin":
            print(f"{Colors.GREEN}✓{Colors.END} Running on macOS")
            return True
        elif system == "Linux":
            print(f"{Colors.YELLOW}⚠{Colors.END} Running on Linux - please ensure prerequisites are installed")
            return True
        else:
            print(f"{Colors.RED}✗{Colors.END} Unsupported OS: {system}")
            return False

    def check_prerequisites(self) -> bool:
        """Check and install prerequisites"""
        print("\n📦 Checking prerequisites...")
        all_good = True

        # Check Docker
        if self.check_command("docker"):
            print(f"  {Colors.GREEN}✓{Colors.END} Docker installed")

            # Check if Docker is running
            success, _ = self.run_command("docker info", check=False)
            if success:
                print(f"  {Colors.GREEN}✓{Colors.END} Docker is running")
            else:
                print(f"  {Colors.RED}✗{Colors.END} Docker is not running. Please start Docker Desktop.")
                return False
        else:
            print(f"  {Colors.RED}✗{Colors.END} Docker not found. Please install Docker Desktop:")
            print("      https://www.docker.com/products/docker-desktop")
            return False

        # Check/Install Task
        if not self.check_command("task"):
            if platform.system() == "Darwin" and self.check_command("brew"):
                self.install_homebrew_package("Task", "go-task")
            else:
                print(f"  {Colors.YELLOW}⚠{Colors.END} Task not found. Please install manually:")
                print("      https://taskfile.dev/installation/")
                all_good = False
        else:
            print(f"  {Colors.GREEN}✓{Colors.END} Task installed")

        # Check/Install jq
        if not self.check_command("jq"):
            if platform.system() == "Darwin" and self.check_command("brew"):
                self.install_homebrew_package("jq")
            else:
                print(f"  {Colors.YELLOW}⚠{Colors.END} jq not found. Please install manually")
                all_good = False
        else:
            print(f"  {Colors.GREEN}✓{Colors.END} jq installed")

        # Check/Install AWS CLI (optional)
        if not self.check_command("aws"):
            print(f"  {Colors.YELLOW}⚠{Colors.END} AWS CLI not found (optional for LocalStack)")
            if platform.system() == "Darwin" and self.check_command("brew"):
                response = input("      Install AWS CLI? (y/n): ")
                if response.lower() == 'y':
                    self.install_homebrew_package("AWS CLI", "awscli")
        else:
            print(f"  {Colors.GREEN}✓{Colors.END} AWS CLI installed")

        return all_good

    def start_services(self) -> bool:
        """Start all services using Task"""
        print("\n🔧 Starting services...")

        success, output = self.run_command("task up")
        if success:
            print(f"  {Colors.GREEN}✓{Colors.END} Services started")
            return True
        else:
            print(f"  {Colors.RED}✗{Colors.END} Failed to start services")
            print(f"  Error: {output}")
            return False

    def run_health_check(self) -> bool:
        """Run health checks on services"""
        print("\n🏥 Running health checks...")

        success, output = self.run_command("task test:health")
        if success:
            print(f"  {Colors.GREEN}✓{Colors.END} All services healthy")
            return True
        else:
            print(f"  {Colors.YELLOW}⚠{Colors.END} Some services may not be healthy")
            return False

    def print_next_steps(self):
        """Print next steps for the user"""
        print(f"\n{Colors.GREEN}{Colors.BOLD}✅ Setup Complete!{Colors.END}")
        print("\n📚 Quick Start Guide:")
        print("  • View all commands:     task --list")
        print("  • Check service health:  task test:health")
        print("  • Run transfer test:     task test:transfer")
        print("  • View logs:            task logs")
        print("  • Stop services:        task down")
        print("\n📖 Full documentation: README.md")
        print(f"\n{Colors.BLUE}Happy coding! 🎉{Colors.END}")

    def run(self):
        """Main setup process"""
        self.print_header()

        # Check OS
        if not self.check_os():
            sys.exit(1)

        # Check prerequisites
        if not self.check_prerequisites():
            print(f"\n{Colors.YELLOW}⚠ Some prerequisites are missing.{Colors.END}")
            response = input("Continue anyway? (y/n): ")
            if response.lower() != 'y':
                sys.exit(1)

        # Start services
        if not self.start_services():
            print(f"\n{Colors.RED}✗ Setup failed. Please check the errors above.{Colors.END}")
            sys.exit(1)

        # Wait a bit for services to stabilize
        print("\n⏳ Waiting for services to stabilize...")
        time.sleep(5)

        # Run health check
        self.run_health_check()

        # Print next steps
        self.print_next_steps()

if __name__ == "__main__":
    setup = Setup()
    try:
        setup.run()
    except KeyboardInterrupt:
        print(f"\n{Colors.YELLOW}Setup interrupted by user{Colors.END}")
        sys.exit(1)
    except Exception as e:
        print(f"\n{Colors.RED}Setup failed: {e}{Colors.END}")
        sys.exit(1)