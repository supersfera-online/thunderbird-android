# MCP server (AI agent access)

Thunderbird for Android can run an optional [Model Context Protocol](https://modelcontextprotocol.io/) server so a trusted agent on your local network can read and send mail through the app.

The server is **off by default**. It listens on the phone's LAN address and requires a bearer token on every request.

## Enable

1. Install this build of Thunderbird for Android.
2. Open **Settings → AI agent access (MCP)**.
3. Turn on **Enable MCP server**.
4. Copy the **Server URL** and **Bearer token**.
5. Leave the persistent notification running while the agent is connected.

Default port: `8765`. You can change it on the same screen.

The server uses MCP Streamable HTTP (`POST`/`GET` `/mcp`) and JSON-RPC 2.0 with protocol version `2025-11-25`.

## Example client config

Cursor / desktop MCP client (`mcp.json`):

```json
{
  "mcpServers": {
    "thunderbird-android": {
      "url": "http://PHONE_LAN_IP:8765/mcp",
      "headers": {
        "Authorization": "Bearer YOUR_TOKEN_FROM_SETTINGS"
      }
    }
  }
}
```

Replace `PHONE_LAN_IP` with the address shown in Settings, and `YOUR_TOKEN_FROM_SETTINGS` with the generated token.

Example initialize request:

```bash
curl -sS http://PHONE_LAN_IP:8765/mcp \
  -H "Authorization: Bearer YOUR_TOKEN_FROM_SETTINGS" \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -d '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-11-25","capabilities":{},"clientInfo":{"name":"curl","version":"1.0"}}}'
```

## Tools

- `list_accounts`
- `list_folders`
- `list_messages` (`folder_id`, `limit`, `unread_only`)
- `search_messages`
- `get_message`
- `mark_read` / `mark_unread`
- `move_message`
- `create_draft`
- `send_message`
- `reply_to_message`

There is no delete tool.

## Security notes

- Anyone who has the token and can reach the phone on the LAN can read and send mail.
- Regenerating the token immediately invalidates the previous one.
- Disable the server when you are not using it.
- The server is intended for a trusted home or office LAN, not the public internet.

