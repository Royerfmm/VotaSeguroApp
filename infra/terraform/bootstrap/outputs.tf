output "state_bucket" {
  description = "Name of the state bucket, used by terraform init -backend-config=\"bucket=...\"."
  value       = aws_s3_bucket.state.bucket
}

output "account_id" {
  description = "AWS account of this lab."
  value       = data.aws_caller_identity.current.account_id
}
