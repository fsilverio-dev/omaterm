#!@TERMUX_PREFIX@/bin/sh
# OmaTerm welcome message, run by the Termux login script.
# OmaTerm updates this file only while it is unmodified. After any change it is yours, and is never changed again.
# Delete it to show the Termux message instead, or run "touch ~/.hushlogin" to show none. It is not recreated.

printf '\033[32m>_\033[0m \033[1mOmaTerm\033[0m v%s\n\n' '@OMATERM_VERSION@'
printf 'Mobile engineering environment\n\n'
printf '\033[32m%-9s\033[0m %s\n' \
    'CLI' 'AI runtime' \
    'Shell' 'Local terminal' \
    'SSH' 'Remote engineering' \
    'Assistant' 'AI conversations' \
    'Sessions' 'Workspace management'
printf '\nPowered by Termux\n\n'
