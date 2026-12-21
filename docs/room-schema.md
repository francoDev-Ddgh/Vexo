# Esquema Room de Vexo (versión 1)

Vexo usa una única base de datos (`vexo.db`) en el módulo `:data`. Las entidades viven en
`data/src/main/java/io/github/francodev_ddgh/vexo/data/db/entity/` y los DAO en `.../db/dao/`.

Room exporta el JSON real del esquema a `data/schemas/` durante una compilación con KSP
(`room.schemaLocation`). Este documento resume el DDL equivalente.

```sql
CREATE TABLE IF NOT EXISTS history (
    videoId TEXT NOT NULL PRIMARY KEY,
    title TEXT NOT NULL,
    channelName TEXT NOT NULL,
    thumbnailUrl TEXT,
    durationMs INTEGER NOT NULL,
    watchedAt INTEGER NOT NULL,
    lastPositionMs INTEGER NOT NULL,
    playCount INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS likes (
    videoId TEXT NOT NULL PRIMARY KEY,
    title TEXT NOT NULL,
    channelName TEXT NOT NULL,
    thumbnailUrl TEXT,
    durationMs INTEGER NOT NULL,
    markedAt INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS dislikes (
    videoId TEXT NOT NULL PRIMARY KEY,
    title TEXT NOT NULL,
    channelName TEXT NOT NULL,
    thumbnailUrl TEXT,
    durationMs INTEGER NOT NULL,
    markedAt INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS subscriptions (
    channelId TEXT NOT NULL PRIMARY KEY,
    channelUrl TEXT NOT NULL,
    name TEXT NOT NULL,
    avatarUrl TEXT,
    subscribedAt INTEGER NOT NULL,
    lastCheckedAt INTEGER
);

CREATE TABLE IF NOT EXISTS search_history (
    query TEXT NOT NULL PRIMARY KEY,
    searchedAt INTEGER NOT NULL
);
```

## Reglas de escritura

- `history` y `search_history` se escriben solo si el modo incógnito está apagado y la lista
  correspondiente no está pausada (`TrackingPolicy`).
- Like y dislike son mutuamente exclusivos: la operación se ejecuta en una transacción atómica
  (`LibraryRepository`).
- Likes, dislikes y suscripciones se bloquean mientras el modo incógnito está activo.
- La exportación/importación es por lista, en JSON versionado (`BackupRepository`).
- Las suscripciones también se pueden importar desde el CSV de Google Takeout
  (`TakeoutImporter`).
