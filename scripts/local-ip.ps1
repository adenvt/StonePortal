# Preferred IPv4 address of this machine, used by start.bat for its banner.
# Mirrors local_ip() in start.sh: skip loopback, link-local and virtual adapters,
# then prefer a private LAN range.
$all = @(Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
    Where-Object {
        $_.IPAddress -notlike '127.*' -and
        $_.IPAddress -notlike '169.254.*' -and
        $_.InterfaceAlias -notmatch 'vEthernet|Hyper-V|WSL|Docker|Loopback'
    } |
    Select-Object -ExpandProperty IPAddress)

if ($all.Count -eq 0) { return }

$lan = @($all | Where-Object { $_ -like '192.168.*' -or $_ -like '10.*' })
if ($lan.Count -gt 0) { $lan[0] } else { $all[0] }
