output "api_url" {
  value = module.platform.api_url
}

output "web_url" {
  value = module.platform.web_url
}

output "web_bucket" {
  value = module.platform.web_bucket
}

output "ecr_repository_urls" {
  value = module.platform.ecr_repository_urls
}

output "bastion_public_dns" {
  value = module.platform.bastion_public_dns
}

output "data_host_private_ip" {
  value = module.platform.data_host_private_ip
}

output "ecs_cluster_name" {
  value = module.platform.ecs_cluster_name
}

output "ecs_asg_names" {
  value = module.platform.ecs_asg_names
}

output "database_endpoints" {
  value = module.platform.database_endpoints
}

output "secret_arns" {
  value = module.platform.secret_arns
}
