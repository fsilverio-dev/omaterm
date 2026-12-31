#!@TERMUX_PREFIX@/bin/sh
# OmaTerm welcome message, run by the Termux login script.
# This file is yours: OmaTerm creates it once, and never changes or recreates it.
# Delete it to show the Termux message instead, or run "touch ~/.hushlogin" to show none.

printf '\033[32m>_\033[0m \033[1mOmaTerm\033[0m v%s\n\n' '@OMATERM_VERSION@'
printf 'Mobile engineering environment\n\n'
printf '\033[32m%-8s\033[0m  %s\n' \
    'WATTS' 'AI runtime' \
    'Shell' 'Local terminal' \
    'SSH' 'Remote engineering' \
    'Sessions' 'Workspace management'
printf '\nPowered by Termux\n\n'
