output "instance_id" {
  value = aws_instance.data.id
}

output "private_ip" {
  value = aws_instance.data.private_ip
}

output "volume_id" {
  value = aws_ebs_volume.data.id
}
