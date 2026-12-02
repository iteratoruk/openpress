# Send one warning of facility local0 to syslogd by datagram, as a Java
# program has to, and find it in /var/log/openpress.log. Run as root.
set -e
word=check$$
python -c "
import socket
s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
s.sendto('<132>provision: $word', ('127.0.0.1', 514))
"
sleep 2
grep "provision: $word" /var/log/openpress.log >/dev/null
