#!/system/bin/sh
# Run by Magisk and KernelSU/KernelSU-Next during installation.
ui_print "- Installing Uhmolah as a privileged system app (call audio permission)"
set_perm_recursive "$MODPATH/system" 0 0 0755 0644
set_perm "$MODPATH/service.sh" 0 0 0755
ui_print "- Screen recording for WhatsApp calls without the share question (applied at boot)"
ui_print "- Done. Reboot the phone."
ui_print "- KernelSU/KernelSU-Next: a metamodule (e.g. meta-overlayfs) is needed to mount system files."
ui_print "- Then check in Uhmolah: Settings > Permissions (three checks)."
