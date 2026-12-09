# NickPlugin Setup Guide (LPC + TAB + PlaceholderAPI)

## 1. Install Plugins
- `NickPlugin` (`NickPlugin-1.0.0.jar`)
- `PlaceholderAPI` (required for LPC and TAB placeholders)
- `LuckPerms` (optional, for real rank prefix/suffix when not nicked)
- `LPC` (optional, for chat formatting)
- `TAB` (optional, hooked automatically in code via TAB API)

## 2. LPC Configuration
In `plugins/LPC/config.yml`, use NickPlugin placeholders in `chat-format`:

```yaml
chat-format: "%nickplugin_prefix%%nickplugin_name%%nickplugin_suffix%&f: {message}"
```

When LPC is installed, NickPlugin automatically disables its fallback chat listener.

## 3. TAB Configuration (Usernames, Sorting, and Subtitles)
NickPlugin 1.0.0 automatically:
- Swaps your real NMS `GameProfile` username and skin so other players see your fake username above your head
- Tells TAB your new profile name (`setExpectedProfileName`) so TAB scoreboard teams keep working
- Sets tablist prefix/name and clears `tabsuffix` and `tagsuffix`
- Clears TAB UnlimitedNameTag extra subtitle lines (`belowname`, `abovename`, `subtitle` from `config.yml`)
- Re-applies on player join (`PlayerLoadEvent`) and `/tab reload` (`TabLoadEvent`)

### Matching TAB Sorting with Fake Ranks (Stops Staff Leak)
If an Owner/Admin nicks as `DEFAULT`, TAB's default `GROUPS` sorting would still put them at the top of the tab list.
To sort nicked players by their fake rank, update `scoreboard-teams.sorting-types` in `plugins/TAB/config.yml`:

```yaml
scoreboard-teams:
  enabled: true
  sorting-types:
    - "PLACEHOLDER_LOW_TO_HIGH:%nickplugin_sort%"
    - "GROUPS:owner,admin,developer,mod,helper,mvp+,mvp,vip+,vip,default"
    - "PLACEHOLDER_A_TO_Z:%nickplugin_name%"
```

Or use `%nickplugin_rank%` with `PLACEHOLDER:%nickplugin_rank%:MVP+,MVP,VIP+,VIP,DEFAULT`.
Alternatively, you can enable `tab-force-sorting: true` in `plugins/NickPlugin/config.yml` to let NickPlugin force a sorted TAB team name directly via TAB API.

### Hiding TAB's `belowname-objective` Subtitle While Nicked
In `plugins/TAB/config.yml`:
```yaml
belowname-objective:
  enabled: true
  disable-condition: "%nickplugin_is_nicked%=true"
```

Make sure `tablist-name-formatting.enabled: true` and `scoreboard-teams.enabled: true` are enabled in `plugins/TAB/config.yml`.

If you also want placeholder-based TAB groups in `plugins/TAB/groups.yml`:
```yaml
_DEFAULT_:
  tabprefix: "%nickplugin_prefix%"
  customtabname: "%nickplugin_name%"
  tabsuffix: "%nickplugin_suffix%"
  tagprefix: "%nickplugin_prefix%"
  tagsuffix: "%nickplugin_suffix%"
```

## 4. Available Placeholders
- `%nickplugin_name%` - Nickname if nicked, otherwise real username
- `%nickplugin_prefix%` - Fake rank prefix if nicked, otherwise LuckPerms prefix
- `%nickplugin_suffix%` - Empty if nicked, otherwise LuckPerms suffix
- `%nickplugin_displayname%` - Prefix + name + suffix
- `%nickplugin_realname%` - Always the real username (even while GameProfile is disguised)
- `%nickplugin_is_nicked%` - `true` or `false`
- `%nickplugin_rank%` - Fake rank name if nicked (`DEFAULT`, `VIP`, `VIP+`, `MVP`, `MVP+`), otherwise empty
- `%nickplugin_sort%` - Numeric sort weight from `rank-sort-priority` when nicked (default `00` when not nicked)
