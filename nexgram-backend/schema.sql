PRAGMA foreign_keys = ON;

-- Apply this schema separately to the test and production databases.
-- Never point both environments at the same database.

CREATE TABLE IF NOT EXISTS users (
  telegram_user_id TEXT PRIMARY KEY,
  username TEXT,
  display_name TEXT,
  created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
  updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
);

CREATE TABLE IF NOT EXISTS wallets (
  telegram_user_id TEXT PRIMARY KEY REFERENCES users(telegram_user_id),
  balance_nex INTEGER NOT NULL DEFAULT 0 CHECK (balance_nex >= 0),
  updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
);

-- Append-only accounting record. Never update or delete ledger entries.
CREATE TABLE IF NOT EXISTS wallet_ledger (
  ledger_id TEXT PRIMARY KEY,
  idempotency_key TEXT NOT NULL UNIQUE,
  from_user_id TEXT REFERENCES users(telegram_user_id),
  to_user_id TEXT REFERENCES users(telegram_user_id),
  amount_nex INTEGER NOT NULL CHECK (amount_nex > 0),
  fee_nex INTEGER NOT NULL DEFAULT 0 CHECK (fee_nex >= 0),
  operation_type TEXT NOT NULL CHECK (operation_type IN ('grant','transfer','admin_adjustment')),
  note TEXT,
  created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now')),
  CHECK (from_user_id IS NOT NULL OR to_user_id IS NOT NULL)
);

CREATE INDEX IF NOT EXISTS wallet_ledger_from_idx ON wallet_ledger(from_user_id, created_at);
CREATE INDEX IF NOT EXISTS wallet_ledger_to_idx ON wallet_ledger(to_user_id, created_at);

CREATE TABLE IF NOT EXISTS nft_collections (
  collection_id TEXT PRIMARY KEY,
  title TEXT NOT NULL,
  description TEXT NOT NULL DEFAULT '',
  is_active INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0,1)),
  created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
);

CREATE TABLE IF NOT EXISTS nft_items (
  item_id TEXT PRIMARY KEY,
  collection_id TEXT NOT NULL REFERENCES nft_collections(collection_id),
  title TEXT NOT NULL,
  description TEXT NOT NULL DEFAULT '',
  rarity TEXT NOT NULL CHECK (rarity IN ('common','uncommon','rare','epic','legendary')),
  image_url TEXT,
  max_supply INTEGER CHECK (max_supply IS NULL OR max_supply > 0),
  created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
);

CREATE TABLE IF NOT EXISTS nft_ownership (
  ownership_id TEXT PRIMARY KEY,
  item_id TEXT NOT NULL REFERENCES nft_items(item_id),
  owner_user_id TEXT NOT NULL REFERENCES users(telegram_user_id),
  granted_by_user_id TEXT REFERENCES users(telegram_user_id),
  equipped INTEGER NOT NULL DEFAULT 0 CHECK (equipped IN (0,1)),
  granted_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
);

CREATE INDEX IF NOT EXISTS nft_ownership_owner_idx ON nft_ownership(owner_user_id, granted_at);

CREATE TABLE IF NOT EXISTS admin_audit (
  audit_id TEXT PRIMARY KEY,
  actor_user_id TEXT NOT NULL,
  action TEXT NOT NULL,
  target_user_id TEXT,
  details_json TEXT NOT NULL DEFAULT '{}',
  created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%fZ','now'))
);

CREATE INDEX IF NOT EXISTS admin_audit_created_idx ON admin_audit(created_at);
