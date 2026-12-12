#!/system/bin/sh
# Körs av Magisk och KernelSU/KernelSU-Next vid installation.
ui_print "- Uhmolah blir systemapp (priv-app) med behörighet för samtalsljud"
set_perm_recursive "$MODPATH/system" 0 0 0755 0644
ui_print "- Klart. Starta om telefonen."
ui_print "- Kontrollera sedan i Uhmolah: Inställningar › Behörigheter › Samtalsljud från båda parter."
