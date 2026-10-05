# Brylnd Discord

A Velocity plugin that links Minecraft accounts with Discord accounts and synchronizes Discord roles with LuckPerms groups.

## Features

- Link Minecraft accounts to Discord using a six-digit verification code.
- Unlink Minecraft and Discord accounts.
- Persist account links in `links.json`.
- Automatically synchronize Discord roles with LuckPerms groups.
- Support administrator account linking, unlinking, lookup, and synchronization.
- Configurable plugin messages using YAML and MiniMessage formatting.
- Built-in Discord bot powered by JDA.
- Automated Gradle builds through GitHub Actions.

## Requirements

- [Velocity](https://velocitypowered.com/)
- Java 25
- [LuckPerms](https://luckperms.net/)
- A Discord bot with access to the target Discord server
- Appropriate Discord bot permissions for reading members and managing roles

## Building

Clone the repository and build the plugin with Gradle:

```bash
git clone https://github.com/berrylandmc/brylnd-discord.git
cd brylnd-discord
./gradlew build
```

On Windows, use:

```bat
gradlew.bat build
```

The compiled plugin will be created in:

```text
build/libs/BrylndDiscord.jar
```

## Installation

1. Build the project or download a release JAR.
2. Copy `BrylndDiscord.jar` into the `plugins` directory of your Velocity proxy.
3. Make sure LuckPerms is installed and enabled.
4. Start the proxy once to generate the plugin data directory.
5. Add your Discord bot token to:

   ```text
   plugins/brylnd-discord/token.txt
   ```

6. Restart the proxy.

The plugin will create the following files in its data directory:

```text
token.txt
links.json
messages.yml
```

### Discord bot token

Create a file named `token.txt` in the plugin data directory and place only the Discord bot token inside it.

Do not commit or share this file.

## Commands

### Player commands

| Command | Description |
| --- | --- |
| `/discord` | Displays the configured Discord invite. |
| `/discord link` | Generates a six-digit account-linking code. |
| `/discord unlink` | Removes the player's Discord link. |

A generated link code is valid for 10 minutes.

### Administrator commands

Administrator commands require the following permission:

```text
brylnd.discord.admin
```

| Command | Description |
| --- | --- |
| `/discord admin link <minecraft> <discord>` | Manually links a Minecraft account to a Discord account. |
| `/discord admin unlink <account>` | Removes an existing account link. |
| `/discord admin lookup <account>` | Displays information about an account link. |
| `/discord admin sync` | Synchronizes Discord roles for all linked accounts. |
| `/discord admin sync <account>` | Synchronizes Discord roles for one linked account. |

The `<account>` argument may be a Minecraft username, Minecraft UUID, or Discord ID where supported.

## Account Linking

The normal linking flow is:

1. A player runs:

   ```text
   /discord link
   ```

2. The plugin generates a six-digit code.
3. The player enters the code in the Discord linking message.
4. The plugin verifies the code and creates the account link.
5. Discord roles are synchronized with the player's LuckPerms groups.

Link data is stored locally in:

```text
links.json
```

## LuckPerms Role Synchronization

The plugin periodically synchronizes Discord roles with LuckPerms groups.

Discord roles are matched to LuckPerms groups using the following group metadata key:

```text
discord-id
```

Example LuckPerms group metadata:

```text
discord-id=<discord-role-id>
```

The automatic synchronization task runs once per minute.

## Configuration

### Messages

Default messages are stored in:

```text
src/main/resources/messages.yml
```

After the first startup, the file is copied into the plugin data directory:

```text
plugins/brylnd-discord/messages.yml
```

Messages support MiniMessage formatting, for example:

```yaml
success: "<green>Operation completed successfully.</green>"
```

Placeholders can be used in messages, such as:

```yaml
link-created: "<green>Your link code is <white><link_code></white>.</green>"
```

## Project Structure

```text
src/
├── main/
│   ├── java/
│   │   └── de/berryland/brylndDiscord/
│   │       ├── BrylndDiscord.java
│   │       ├── command/
│   │       ├── discord/
│   │       ├── link/
│   │       ├── luckperms/
│   │       └── message/
│   ├── resources/
│   │   ├── messages.yml
│   │   └── velocity-plugin.json
│   └── templates/
└── ...
```

## Dependencies

The project uses:

- Velocity API
- LuckPerms API
- JDA
- SnakeYAML
- Gson
- Gradle Shadow plugin

## Continuous Integration

GitHub Actions automatically builds the project on:

- Pushes to `master`
- Pull requests targeting `master`

The workflow uses Java 25 and uploads the generated plugin JAR as a build artifact.

## Security

- Never commit `token.txt`.
- Keep your Discord bot token private.
- Use the minimum Discord permissions required by the bot.
- Review role-management permissions before running the plugin on a production server.

## Author

Created by **Sono** for BerrylandMC.

## License

No license has currently been specified for this project.
