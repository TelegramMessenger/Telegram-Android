# DeGram: remaining client work (for Claude Code)

Done in this branch (new files, no edits of big Telegram files):

- `DegramPremium` / `UserConfig`: limit 30, personal premium 50.
- `DegramApi`: talks to `backend/` (register, pay). Called from `UserConfig.loadConfig()`.
- `DeletedMessagesStore`: own SQLite for deleted messages (`saveMessage`, `isDeleted`, `getMessages`).
- `WebOverlayDrawable`: animated cobweb (`animateIn()`, `setClipPath()`), draw BEFORE the text.
- `DegramPremiumActivity`: plans and purchase screen (Stars / TON).

Needs hooks in large files (do these with a local checkout, they cannot be done through the GitHub connector):

1. **Deleted messages are kept.**
   - `MessagesController` (updates `TL_updateDeleteMessages`, `TL_updateDeleteChannelMessages`) and `MessagesStorage.markMessagesAsDeleted`: before deleting, load the messages and call `DeletedMessagesStore.getInstance().saveMessage(account, dialogId, msg)`.
   - `ChatActivity` handler of `NotificationCenter.messagesDeleted`: for ids where `isDeleted(...)` is true keep the `MessageObject` in the list, set a flag, and call the cell's web `animateIn()` instead of the removal animation.
   - On chat open merge `getMessages(account, dialogId)` into the list.
   - `ChatMessageCell`: if the flag is set, set the bounds of a `WebOverlayDrawable` to the bubble, `setClipPath(bubblePath)`, and draw it after the bubble background and BEFORE text, so text is on top of the web. Draw the strips/rings with the same drawable.
2. **Entry point of the purchase screen.** Add a row "DeGram Premium" in `SettingsActivity` that does `presentFragment(new DegramPremiumActivity())`. Also open it when the user tries to add an account beyond `UserConfig.getMaxAccountCount()` (`LaunchActivity` / `DrawerLayoutAdapter` / account selector).
3. **Account limit UI.** Grep `MAX_ACCOUNT_COUNT` and `getMaxAccountCount` and make sure drawer, account selector and push registration handle up to 50 accounts.
4. **Write in chat from any account without switching.** Add an account picker next to the send button in `ChatActivity`; send through `SendMessagesHelper.getInstance(otherAccount)` to the same peer (resolve the user/chat in that account by username or id first). Also allow per-account management from one screen (list of accounts with unread count, mute, log out).
5. **iOS-style profile** (animations, transcription, flying gifts) in `ProfileActivity` and related cells.
6. **Privacy notice.** `DegramApi` sends Telegram user ids, username, first name, app version, device model. Show a disclosure on first launch and add an opt-out switch.

Backend base URL is `DegramApi.BASE_URL`; admin panel is in `backend/`.
