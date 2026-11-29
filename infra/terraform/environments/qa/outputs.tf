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

output "k3s_server_private_ip" {
  value = module.platform.k3s_server_private_ip
}

output "worker_asg_name" {
  value = module.platform.worker_asg_name
}

output "secret_arns" {
  value = module.platform.secret_arns
}
