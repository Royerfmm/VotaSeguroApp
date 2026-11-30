# Creates the S3 bucket that keeps the remote Terraform state of one environment.
# Run it once per AWS Academy lab (one lab for QA, another for PROD) with local state:
#   terraform init && terraform apply -var environment=qa
# The bucket name includes the account id, so the QA state can never be written into the PROD account.

data "aws_caller_identity" "current" {}

locals {
  bucket_name = "votaseguro-${var.environment}-tfstate-${data.aws_caller_identity.current.account_id}"
}

# Created with the AWS CLI (see modules/s3-bucket). The state is the only record of what Terraform manages, so
# the bucket is never deleted by Terraform, not even with terraform destroy.
module "bucket" {
  source = "../modules/s3-bucket"

  name          = local.bucket_name
  force_destroy = false
}

# Keeps every previous state version, so a broken apply can be rolled back.
resource "aws_s3_bucket_versioning" "state" {
  bucket = module.bucket.name

  versioning_configuration {
    status = "Enabled"
  }
}

# The state holds generated passwords: it is encrypted at rest.
resource "aws_s3_bucket_server_side_encryption_configuration" "state" {
  bucket = module.bucket.name

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_public_access_block" "state" {
  bucket = module.bucket.name

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_ownership_controls" "state" {
  bucket = module.bucket.name

  rule {
    object_ownership = "BucketOwnerEnforced"
  }
}

# Old state versions are kept for 90 days only, to limit storage costs.
resource "aws_s3_bucket_lifecycle_configuration" "state" {
  bucket = module.bucket.name

  rule {
    id     = "expire-old-state-versions"
    status = "Enabled"

    filter {}

    noncurrent_version_expiration {
      noncurrent_days = 90
    }
  }
}

# Rejects any request that does not use TLS.
resource "aws_s3_bucket_policy" "state" {
  bucket = module.bucket.name

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid       = "DenyInsecureTransport"
        Effect    = "Deny"
        Principal = "*"
        Action    = "s3:*"
        Resource  = [module.bucket.arn, "${module.bucket.arn}/*"]
        Condition = {
          Bool = { "aws:SecureTransport" = "false" }
        }
      }
    ]
  })

  depends_on = [aws_s3_bucket_public_access_block.state]
}
