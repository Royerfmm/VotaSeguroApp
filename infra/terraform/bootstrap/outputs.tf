output "state_bucket" {
  description = "Name of the state bucket, used by terraform init -backend-config=\"bucket=...\"."
  value       = module.bucket.name
}

output "account_id" {
  description = "AWS account of this lab."
  value       = data.aws_caller_identity.current.account_id
}
