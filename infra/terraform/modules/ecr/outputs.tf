output "repository_urls" {
  value = { for name, repo in aws_ecr_repository.service : name => repo.repository_url }
}

output "registry" {
  description = "Registry host (account.dkr.ecr.region.amazonaws.com)."
  value       = split("/", values(aws_ecr_repository.service)[0].repository_url)[0]
}
