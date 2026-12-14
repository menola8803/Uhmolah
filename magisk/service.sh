#!/system/bin/sh
# Körs av Magisk/KernelSU-Next (som root) vid varje start.
# Skärminspelning utan frågan "Vill du dela skärmen med Uhmolah?": appen får spela in skärm och ljud
# vid WhatsApp-samtal direkt, så att ingen tid går förlorad. Kan ångras med:
#   appops set se.snc.uhmolah PROJECT_MEDIA default
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 2; done
sleep 5
appops set se.snc.uhmolah PROJECT_MEDIA allow
