#!/bin/bash

# Install APEX CLI globally
echo "🚀 Installing APEX CLI..."

cd scripts
npm install
npm link

echo "✅ APEX CLI installed successfully!"
echo "Run 'apex --help' to get started"