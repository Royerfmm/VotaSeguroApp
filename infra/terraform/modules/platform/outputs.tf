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

output "k3s_server_private_ip" {
  value = module.k3s.server_private_ip
}

output "k3s_data_node_instance_id" {
  value = module.k3s.data_instance_id
}

output "worker_asg_name" {
  value = module.k3s.worker_asg_name
}

output "secret_arns" {
  value = module.secrets.secret_arns
}
