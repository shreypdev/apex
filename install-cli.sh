#!/bin/bash
# Install APEX CLI

set -e

cd "$(dirname "$0")/apps/cli"
npm install
npm run build
npm link

echo ""
echo "✅ APEX CLI installed successfully!"
echo ""
echo "Try these commands:"
echo "  apex health       - Check service health"
echo "  apex test transfer - Run transfer test"
echo "  apex help         - Show all commands"
