#!/bin/bash
# Turns an Amazon Linux 2023 instance into a NAT for the private subnets.
set -euo pipefail

dnf install -y iptables-services
systemctl enable --now iptables

cat > /etc/sysctl.d/90-nat.conf <<'CONF'
net.ipv4.ip_forward = 1
CONF
sysctl --system

# Primary network interface (ens5 on Nitro instances).
IFACE="$(ip route show default | awk '{print $5; exit}')"
iptables -t nat -F POSTROUTING
iptables -t nat -A POSTROUTING -o "$IFACE" -j MASQUERADE
iptables -F FORWARD
iptables -A FORWARD -j ACCEPT
service iptables save
