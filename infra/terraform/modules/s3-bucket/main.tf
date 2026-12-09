# S3 bucket created with the AWS CLI instead of the aws_s3_bucket resource. AWS Academy denies
# s3:GetBucketObjectLockConfiguration with a service control policy, and the aws_s3_bucket resource always reads
# that setting, so it fails even after the bucket is created. The settings of the bucket (encryption, versioning,
# policy, website...) are still managed by Terraform with the aws_s3_bucket_* resources, which take the name.
#
# The commands run where Terraform runs (GitHub Actions or your computer) and need the AWS CLI. They work in
# bash and in the Windows command prompt.

data "aws_region" "current" {}

data "aws_default_tags" "current" {}

locals {
  region   = data.aws_region.current.region
  location = local.region == "us-east-1" ? "" : " --create-bucket-configuration LocationConstraint=${local.region}"
  tags     = merge(data.aws_default_tags.current.tags, var.tags)
  tag_set  = join(",", [for key in sort(keys(local.tags)) : "{Key=${key},Value=${local.tags[key]}}"])
}

# Only the name and the delete flag are inputs: changing them replaces the bucket, changing the tags does not.
resource "terraform_data" "bucket" {
  input = {
    name             = var.name
    region           = local.region
    delete_on_remove = var.force_destroy
  }

  # create-bucket fails when the bucket already exists outside us-east-1; head-bucket then confirms it is ours.
  provisioner "local-exec" {
    command     = "aws s3api create-bucket --bucket ${self.input.name} --region ${self.input.region}${local.location} || aws s3api head-bucket --bucket ${self.input.name} --region ${self.input.region}"
    environment = { AWS_PAGER = "" }
  }

  provisioner "local-exec" {
    when        = destroy
    command     = self.input.delete_on_remove ? "aws s3 rb s3://${self.input.name} --force --region ${self.input.region}" : "echo Bucket ${self.input.name} kept"
    environment = { AWS_PAGER = "" }
  }
}

# Cost allocation tags of the bucket (the provider default tags plus the module tags). The value is not quoted:
# the Windows command prompt would pass the quotes to the AWS CLI, and it has no spaces, so no shell splits it.
resource "terraform_data" "tags" {
  triggers_replace = [terraform_data.bucket.output.name, local.tag_set]

  provisioner "local-exec" {
    command     = "aws s3api put-bucket-tagging --bucket ${terraform_data.bucket.output.name} --region ${local.region} --tagging TagSet=[${local.tag_set}]"
    environment = { AWS_PAGER = "" }
  }
}
