# Private bucket with the Docker Compose files (and the n8n workflows) that the hosts download at boot.
# Terraform uploads them from the repository, so a change in infra/compose or infra/n8n reaches the hosts on
# the next apply and the next instance start.

locals {
  tags = merge(var.tags, { Component = "configuration" })
}

resource "aws_s3_bucket" "config" {
  bucket        = var.bucket_name
  force_destroy = true

  tags = local.tags
}

resource "aws_s3_bucket_public_access_block" "config" {
  bucket = aws_s3_bucket.config.id

  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_server_side_encryption_configuration" "config" {
  bucket = aws_s3_bucket.config.id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_object" "file" {
  for_each = var.files

  bucket = aws_s3_bucket.config.id
  key    = each.key
  source = each.value
  etag   = filemd5(each.value)

  tags = local.tags
}
