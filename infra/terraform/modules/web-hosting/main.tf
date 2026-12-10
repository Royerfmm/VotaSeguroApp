# S3 bucket that serves the web console (static files built by Vite), as in the architecture.
# Cloudflare will sit in front of it when a domain is available.

locals {
  tags = merge(var.tags, { Component = "web-hosting", Service = "web" })
}

# Created with the AWS CLI: see modules/s3-bucket.
module "bucket" {
  source = "../s3-bucket"

  name          = var.bucket_name
  force_destroy = var.force_destroy
  tags          = local.tags
}

resource "aws_s3_bucket_ownership_controls" "web" {
  bucket = module.bucket.name

  rule {
    object_ownership = "BucketOwnerEnforced"
  }
}

# The site is public: only the bucket policy may grant access, never object ACLs.
resource "aws_s3_bucket_public_access_block" "web" {
  bucket = module.bucket.name

  block_public_acls       = true
  ignore_public_acls      = true
  block_public_policy     = false
  restrict_public_buckets = false
}

resource "aws_s3_bucket_website_configuration" "web" {
  bucket = module.bucket.name

  index_document {
    suffix = "index.html"
  }

  # Single page app: unknown paths return index.html and the React router takes over.
  error_document {
    key = "index.html"
  }
}

resource "aws_s3_bucket_policy" "public_read" {
  bucket = module.bucket.name

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid       = "PublicReadOfTheWebApp"
        Effect    = "Allow"
        Principal = "*"
        Action    = "s3:GetObject"
        Resource  = "${module.bucket.arn}/*"
      }
    ]
  })

  depends_on = [aws_s3_bucket_public_access_block.web]
}
