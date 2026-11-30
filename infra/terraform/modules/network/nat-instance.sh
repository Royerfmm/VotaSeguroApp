#!/bin/bash
# Turns an Amazon Linux 2023 instance into a NAT for the private subnets. The rules are kept by the nftables
# service, so they are loaded again on every start of the instance (stop-env.ps1 / start-env.ps1).
set -euxo pipefail

cat > /etc/sysctl.d/90-nat.conf <<'CONF'
net.ipv4.ip_forward = 1
CONF
sysctl -w net.ipv4.ip_forward=1

# nftables is usually in the image already; dnf needs a lot of memory, so it only runs when it is missing.
command -v nft >/dev/null || dnf install -y nftables

# Primary network interface (ens5 on Nitro instances).
IFACE="$(ip route show default | awk '{print $5; exit}')"

cat > /etc/sysconfig/nftables.conf <<CONF
flush ruleset
table ip nat {
  chain postrouting {
    type nat hook postrouting priority srcnat; policy accept;
    oifname "$IFACE" masquerade
  }
}
CONF

systemctl enable nftables
systemctl restart nftables
nft list ruleset
