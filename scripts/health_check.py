#!/usr/bin/env python3
"""
APEX Payment Rail - Health Check
Checks the health status of all services
"""

import requests
import json
import sys
from typing import Dict, List, Tuple
from dataclasses import dataclass
from datetime import datetime
import time

@dataclass
class Service:
    name: str
    url: str
    health_endpoint: str
    port: int
    required: bool = True

class HealthChecker:
    def __init__(self):
        self.services = [
            Service("PostgreSQL", "localhost", None, 5432, True),
            Service("Redis", "localhost", None, 6379, True),
            Service("Kafka", "localhost", None, 9092, True),
            Service("US Bank", "http://localhost:8181", "/health", 8181, True),
            Service("CA Bank", "http://localhost:8182", "/health", 8182, True),
            Service("Payment Orchestrator", "http://localhost:8090", "/health", 8090, False),
            Service("Grafana", "http://localhost:3000", "/api/health", 3000, False),
            Service("Jaeger", "http://localhost:16686", "/", 16686, False),
        ]
        self.results = {}

    def check_port(self, host: str, port: int, timeout: float = 1.0) -> bool:
        """Check if a port is open"""
        import socket
        sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        sock.settimeout(timeout)
        try:
            result = sock.connect_ex((host, port))
            sock.close()
            return result == 0
        except:
            return False

    def check_http_health(self, url: str, timeout: float = 2.0) -> Tuple[bool, Dict]:
        """Check HTTP health endpoint"""
        try:
            response = requests.get(url, timeout=timeout)
            if response.status_code == 200:
                try:
                    return True, response.json()
                except:
                    return True, {"status": "ok"}
            return False, {"error": f"HTTP {response.status_code}"}
        except requests.exceptions.ConnectionError:
            return False, {"error": "Connection refused"}
        except requests.exceptions.Timeout:
            return False, {"error": "Timeout"}
        except Exception as e:
            return False, {"error": str(e)}

    def check_service(self, service: Service) -> Dict:
        """Check a single service"""
        result = {
            "name": service.name,
            "port": service.port,
            "status": "unknown",
            "details": {}
        }

        # First check if port is open
        if not self.check_port("localhost", service.port):
            result["status"] = "down"
            result["details"]["error"] = "Port not accessible"
            return result

        # If service has health endpoint, check it
        if service.health_endpoint and service.url:
            health_url = f"{service.url}{service.health_endpoint}"
            is_healthy, details = self.check_http_health(health_url)
            result["status"] = "healthy" if is_healthy else "unhealthy"
            result["details"] = details
        else:
            # For services without health endpoint, port check is enough
            result["status"] = "up"
            result["details"]["port"] = "accessible"

        return result

    def print_results(self):
        """Print health check results"""
        print("\n" + "="*50)
        print("🏥 APEX Service Health Check")
        print("="*50)
        print(f"Timestamp: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}")
        print("-"*50)

        required_healthy = True
        optional_count = {"healthy": 0, "total": 0}

        for service in self.services:
            result = self.results.get(service.name, {})
            status = result.get("status", "unknown")

            # Choose emoji based on status
            if status in ["healthy", "up"]:
                emoji = "✅"
                color = "\033[92m"  # Green
            elif status == "unhealthy":
                emoji = "⚠️"
                color = "\033[93m"  # Yellow
            else:
                emoji = "❌"
                color = "\033[91m"  # Red

            # Print service status
            required_tag = " [REQUIRED]" if service.required else ""
            print(f"{emoji} {color}{service.name:20}{required_tag}\033[0m")
            print(f"   Port: {service.port:5} | Status: {status}")

            if result.get("details"):
                details = result["details"]
                if "error" in details:
                    print(f"   Error: {details['error']}")
                elif "status" in details:
                    print(f"   Details: {json.dumps(details, indent=12)[:100]}")

            # Track overall health
            if service.required and status not in ["healthy", "up"]:
                required_healthy = False
            if not service.required:
                optional_count["total"] += 1
                if status in ["healthy", "up"]:
                    optional_count["healthy"] += 1

        # Print summary
        print("-"*50)
        if required_healthy:
            print("✅ \033[92mAll required services are healthy!\033[0m")
        else:
            print("❌ \033[91mSome required services are not healthy!\033[0m")

        if optional_count["total"] > 0:
            print(f"📊 Optional services: {optional_count['healthy']}/{optional_count['total']} healthy")

        print("="*50)

        return required_healthy

    def run(self, timeout: int = 30) -> bool:
        """Run health checks with retry logic"""
        print("🔍 Checking services...")

        # Check all services
        for service in self.services:
            self.results[service.name] = self.check_service(service)

        # Print results
        all_healthy = self.print_results()

        if not all_healthy:
            print("\n💡 Tip: If services are still starting, wait a moment and try again.")
            print("   Run: task test:health")

        return all_healthy

    def watch(self, interval: int = 5):
        """Continuously monitor service health"""
        print("👀 Monitoring services (Press Ctrl+C to stop)...")
        try:
            while True:
                # Clear screen (works on Unix-like systems)
                print("\033[2J\033[H")

                # Run health check
                self.run()

                # Wait before next check
                time.sleep(interval)
        except KeyboardInterrupt:
            print("\n\nMonitoring stopped.")

def main():
    """Main entry point"""
    import argparse

    parser = argparse.ArgumentParser(description="Check health of APEX services")
    parser.add_argument("--watch", action="store_true", help="Continuously monitor services")
    parser.add_argument("--interval", type=int, default=5, help="Watch interval in seconds")
    parser.add_argument("--json", action="store_true", help="Output as JSON")

    args = parser.parse_args()

    checker = HealthChecker()

    if args.watch:
        checker.watch(args.interval)
    else:
        all_healthy = checker.run()
        if args.json:
            print(json.dumps(checker.results, indent=2))

        sys.exit(0 if all_healthy else 1)

if __name__ == "__main__":
    main()