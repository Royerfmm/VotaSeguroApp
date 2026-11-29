# One private Docker image repository per microservice. Each lab (QA, PROD) has its own repositories; the
# pipeline pushes the same image (same digest) to QA first and, after approval, to PROD.

locals {
  tags = merge(var.tags, { Component = "container-registry" })
}

resource "aws_ecr_repository" "service" {
  for_each = toset(var.services)

  name = "${var.name_prefix}/${each.key}"
  # A tag (the commit SHA) always points to the same image: no one can overwrite what was tested in QA.
  image_tag_mutability = "IMMUTABLE"
  force_delete         = var.force_delete

  image_scanning_configuration {
    scan_on_push = true
  }

  encryption_configuration {
    encryption_type = "AES256"
  }

  tags = merge(local.tags, { Service = each.key })
}

resource "aws_ecr_lifecycle_policy" "service" {
  for_each = aws_ecr_repository.service

  repository = each.value.name
  policy = jsonencode({
    rules = [
      {
        rulePriority = 1
        description  = "Keep only the latest ${var.keep_images} images"
        selection = {
          tagStatus   = "any"
          countType   = "imageCountMoreThan"
          countNumber = var.keep_images
        }
        action = { type = "expire" }
      }
    ]
  })
}
