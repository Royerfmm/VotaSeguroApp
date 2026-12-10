output "bucket_name" {
  value = module.bucket.name
}

output "files_version" {
  description = "Changes whenever an uploaded file changes."
  value       = md5(join(",", [for key, object in aws_s3_object.file : "${key}:${object.etag}"]))
}
