# Security

Please report a vulnerability privately through **Security > Report a vulnerability** on this repository, not in a public issue. If that button is missing, open an issue that only asks for a private contact.

What Dusk stores and where:

- Media server keys are in `~/.config/dusk/media.json`, readable only by you. The key goes only to the address you entered; redirects are refused. Over plain `http://` it travels unencrypted, so use `https://` outside your own network.
- An Anthropic key, if you use a file, belongs in `~/.config/dusk/anthropic.key` with mode 600.
- Dusk AI chats are in `~/.local/share/dusk/chats`, readable only by you.
- Dusk AI has no tool that runs shell commands, and asks before it opens a link.
- The installer's backups contain copies of these settings.
