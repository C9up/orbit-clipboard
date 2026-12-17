# @c9up/orbit-clipboard

The system clipboard, one call in the browser and on a phone.

```ts
import { readText, writeText } from "@c9up/orbit-clipboard";

await writeText(safetyCode);
const pasted = await readText(); // "" when it holds no text
```

- **Browser**: `navigator.clipboard` — a secure page (https, localhost);
  reading asks the user.
- **Phone**: a Kotlin module over `ClipboardManager` (`android/`), part of
  orbit's native registry (`@c9up/orbit/modules`), which an app built by
  `ream android:*` includes and registers — nothing to wire. React
  Native's autolinking leaves it out. The app's bundle takes `index.rn` in
  place of `index` (the `react-native` export condition and field).
  Android lets an app read the clipboard only while it has focus (10+),
  answering an app out of focus with an empty clipboard, which `readText`
  turns into `E_ORBIT_CLIPBOARD_DENIED` when the app's activity is paused
  (another app in front); under a dialog of the app's own the activity
  stays resumed, and an empty clipboard reads `""`. Android tells the user
  when an app reads what another app copied (12+).
- **Server**: there is no clipboard; both calls reject.

Plain text only.

## Errors

Every failure carries a `code`, and is an instance of the class of that name in the `errors` export (`error instanceof errors.E_ORBIT_CLIPBOARD_DENIED`):

| Code | Cause |
|---|---|
| `E_ORBIT_CLIPBOARD_UNAVAILABLE` | No clipboard to reach: the server, an insecure page, an app built without the module; or the phone's clipboard service failed (a clip larger than Android passes between apps, about 1 MB). |
| `E_ORBIT_CLIPBOARD_DENIED` | The platform refused: no permission, or the page / app was not in focus. |
| `E_ORBIT_CLIPBOARD_TOO_LARGE` | On a phone, the clipboard holds a file (a `content://` item) of more than 1,048,576 characters of text: `readText` stops reading there rather than load it whole. |

## License

MIT
