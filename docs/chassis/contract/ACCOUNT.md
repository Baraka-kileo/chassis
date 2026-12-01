# The Account block (for devs)

Chassis is a fork of Mochy Music by realidkroo (GPL-3.0). Builder guide: wiki page
"Signing in". Status: **built** on `proof/home-block` (roadmap step 5e, row 6). No new job, so the
module api stays 3: the account parts were already in `MochyModule`.

## The shape

| Part | Where | What |
|---|---|---|
| Sign-in | `MochyModule.signIn: SignInSpec?` | the page to open, the sites it may pass through, the site whose requests carry the account |
| Header | `MochyModule.onSignInHeader(name, value, url)` | every header the sign-in page sends from that site; return true when the account is in |
| State | `accountState()`, `verifyAccount()`, `signOut()` | SignedOut, SignedIn(label) or Expired(reason) |

## Web and script modules

A manifest may have a `signIn` block:

```json
"signIn": {
  "url": "https://music.example.com/login",
  "origins": ["https://id.example.com"],
  "session": ["https://music.example.com"],
  "headers": ["authorization"],
  "desktop": false,
  "title": "Sign in to Example",
  "subtitle": "Your playlists in Chassis"
}
```

| Rule | Why |
|---|---|
| `url`, `origins`, `session` must be https; `session` defaults to the url's site | the sheet reads headers only there |
| `headers`: plain names, at most 4; names the network sets itself (`host`, `user-agent`, `accept`, `content-type`…) are dropped | the module keeps only what it named |
| no usable `url` or no header left: no sign-in at all | a broken block shows no button that can't work |
| a value is at most 8 KB, one line | a header can't smuggle a second header |
| kept in the module's own sealed storage, key `signin.<name>` | SecretGuard still refuses Mochy's own secrets and protected keys |
| the sheet refuses Mochy's protected sign-in sites (Google, YouTube, Last.fm…) for any module that isn't built in | a module can't read the app's own accounts |

After sign-in: `accountState()` is SignedIn ("Signed in"). A server module gets the kept headers on
every request to its own address. A script reads them with `storage.get("signin.authorization")`
and adds them to its own `fetch`. Sign out clears them.

## YouTube

Row 6 moves the account's name and picture (`accountInfo`) into `YouTubeModule`: Profile, Home and
the two sign-in screens ask the module, and get nothing while it's off. Signing in to YouTube is
still the app's own YouTube sign-in screen; it moves into the module's `signIn` with row 9.

## Tests

`SignInManifestTest`: a good block, header names cleaned, http and empty blocks give no sign-in.
