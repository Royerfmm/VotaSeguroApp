# Daily database backups (PROD). The data host dumps the three databases to this private bucket every day; the
# bucket deletes dumps older than safeguards.backup_retention_days. Restore steps: infra/terraform/README.md.

locals {
  backups_enabled = var.safeguards.backup_retention_days > 0
}

module "backups" {
  source = "../s3-bucket"
  count  = local.backups_enabled ? 1 : 0

  name = "${local.name_prefix}-backups-${local.account_id}"
  tags = { Component = "backups" }
}

resource "aws_s3_bucket_public_access_block" "backups" {
  count = local.backups_enabled ? 1 : 0

  bucket = module.backups[0].name

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_server_side_encryption_configuration" "backups" {
  count = local.backups_enabled ? 1 : 0

  bucket = module.backups[0].name

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "backups" {
  count = local.backups_enabled ? 1 : 0

  bucket = module.backups[0].name

  rule {
    id     = "expire-old-dumps"
    status = "Enabled"

    filter {}

    expiration {
      days = var.safeguards.backup_retention_days
    }
  }
}
