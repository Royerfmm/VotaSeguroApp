output "endpoints" {
  description = "Host and port of each database, by microservice."
  value = {
    for name, db in aws_db_instance.this : name => { host = db.address, port = db.port }
  }
}

output "security_group_id" {
  value = aws_security_group.rds.id
}
