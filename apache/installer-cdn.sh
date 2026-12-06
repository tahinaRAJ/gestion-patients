#!/bin/bash
# Installe le VirtualHost Apache du CDN (a lancer une fois) :  sudo ./apache/installer-cdn.sh
set -e

NOM="cdn.gestionpatients.mg"
RACINE="/var/www/html/$NOM"
ICI="$(cd "$(dirname "$0")" && pwd)"

if [ "$(id -u)" -ne 0 ]; then
    echo "A lancer avec sudo : sudo $0"
    exit 1
fi

echo "1) Dossier du CDN : $RACINE"
mkdir -p "$RACINE"
# L'utilisateur qui lance qrcode-generator doit pouvoir y ecrire
chown "${SUDO_USER:-$USER}:www-data" "$RACINE"
chmod 775 "$RACINE"

echo "2) VirtualHost"
cp "$ICI/$NOM.conf" "/etc/apache2/sites-available/$NOM.conf"
a2enmod -q headers
a2ensite -q "$NOM"

echo "3) /etc/hosts"
if ! grep -qE "^[^#]*[[:space:]]$NOM([[:space:]]|$)" /etc/hosts; then
    echo "127.0.0.1   $NOM" >> /etc/hosts
fi

echo "4) Apache"
apache2ctl configtest
systemctl restart apache2

echo ""
echo "CDN pret : http://$NOM/"
