output "bucket_name" {
  value = module.bucket.name
}

output "website_url" {
  description = "Public URL of the web app (S3 website endpoint, HTTP)."
  value       = "http://${aws_s3_bucket_website_configuration.web.website_endpoint}"
}
