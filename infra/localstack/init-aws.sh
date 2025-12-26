#!/bin/bash
# LocalStack initialization script

echo "Initializing LocalStack resources..."

# Create S3 buckets
awslocal s3 mb s3://apex-documents
awslocal s3 mb s3://apex-exports

# Create SQS queues
awslocal sqs create-queue --queue-name apex-transfers
awslocal sqs create-queue --queue-name apex-notifications

# Create SNS topics
awslocal sns create-topic --name apex-events

# Create KMS key
awslocal kms create-key --description "APEX encryption key"

echo "LocalStack initialization complete!"
