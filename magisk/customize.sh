#!/system/bin/sh
# Run by Magisk and KernelSU/KernelSU-Next during installation.
ui_print "- Installing Uhmolah as a privileged system app (call audio permission)"
set_perm_recursive "$MODPATH/system" 0 0 0755 0644
ui_print "- Done. Reboot the phone."
ui_print "- Then check in Uhmolah: Settings > Permissions > Call audio from both parties."
