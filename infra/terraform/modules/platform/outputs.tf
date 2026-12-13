output "api_url" {
  description = "Public API URL (API Gateway)."
  value       = module.api_gateway.api_url
}

output "web_url" {
  description = "Public URL of the web app."
  value       = module.web.website_url
}

output "web_bucket" {
  value = module.web.bucket_name
}

output "ecr_repository_urls" {
  value = module.ecr.repository_urls
}

output "bastion_public_dns" {
  value = module.bastion.public_dns
}

output "data_host_private_ip" {
  value = module.data_host.private_ip
}

output "database_endpoints" {
  value = module.rds.endpoints
}

output "ecs_cluster_name" {
  value = module.ecs.cluster_name
}

output "ecs_asg_names" {
  value = module.ecs.asg_names
}

output "secret_arns" {
  value = module.secrets.secret_arns
}
