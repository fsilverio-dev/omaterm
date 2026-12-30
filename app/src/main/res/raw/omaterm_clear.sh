# Shows a compact OmaTerm header after "clear" in interactive local Bash shells.
# OmaTerm creates this file, and updates it only while it is unmodified. If you delete it, it is not recreated.
# Use "command clear" for the standard behaviour, or "unset -f clear" in ~/.bashrc to disable it.

# Other shells also read this directory. The rest is only parsed after these checks, which matters if "clear"
# is already an alias, since that would be expanded in the function definition.
[ -n "${BASH_VERSION-}" ] || return 0
case $- in *i*) ;; *) return 0 ;; esac
[ -z "${SSH_CONNECTION-}${SSH_CLIENT-}${SSH_TTY-}" ] || return 0
alias clear >/dev/null 2>&1 && return 0
declare -F clear >/dev/null && return 0

clear() {
    command clear "$@" || return
    # Other options, like -V, may not clear the screen.
    case "$*" in ''|-x) ;; *) return 0 ;; esac
    if test -t 1 && ! test -f ~/.hushlogin && test -z "${TERMUX_HUSHLOGIN-}"; then
        printf '\033[32m>_\033[0m \033[1mOmaTerm\033[0m v%s\n\n' '@OMATERM_VERSION@'
    fi
    return 0
}
