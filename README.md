# Euryalus

**The baremetal plugin core.** Euryalus is the foundation layer that every other plugin
on the network is built on top of. It is deliberately *small* — it does not implement
game features. Instead it provides the handful of primitives that **almost every plugin
re-invents badly**: lifecycle management, commands, events, scheduling, config, text,
menus and shared services.

Write your feature plugins against Euryalus and they stop shipping the same boilerplate
over and over. They share one well-tested core.

```
Feature plugins  ─►  Skyblock   Duels   Bedwars   Cosmetics   …
                          │        │       │          │
                          └────────┴───┬───┴──────────┘
                                       ▼
                                 ┌───────────┐
                                 │  Euryalus │   ← this repo (the core)
                                 └───────────┘
                                       ▼
                                 Paper API 1.21.x
```

---

## At a glance

| Subsystem | Package | What it gives you |
|-----------|---------|-------------------|
| **Plugin base & lifecycle** | `gg.euryalus.plugin` | `EuryalusPlugin` (extend instead of `JavaPlugin`), sealed lifecycle, `load/enable/disable` hooks |
| **Modules** | `gg.euryalus.plugin` | Split a plugin into ordered, independently enabled/disabled features |
| **Terminables** | `gg.euryalus.terminable` | Bind any resource to a module/plugin; it's auto-closed on shutdown |
| **Services** | `gg.euryalus.service` | Server-wide, type-keyed registry (lightweight DI) |
| **Commands** | `gg.euryalus.command` | Fluent command builder backed by Brigadier, with subcommands, permissions and tab-completion |
| **Events** | `gg.euryalus.event` | Functional, filterable, self-unregistering event subscriptions |
| **Scheduler** | `gg.euryalus.scheduler` | Fluent task builder over the Bukkit scheduler with cancellable handles |
| **Config** | `gg.euryalus.config` | Managed YAML files with jar-resource defaults and component getters |
| **Text** | `gg.euryalus.text` | MiniMessage / legacy parsing helpers |
| **Items** | `gg.euryalus.item` | `ItemBuilder` with Adventure names/lore, glow, flags |
| **Menus** | `gg.euryalus.menu` | Inventory GUI framework with click routing via `InventoryHolder` |
| **Cooldowns** | `gg.euryalus.cooldown` | Generic, thread-safe keyed cooldowns |

---

## Requirements

* **Java 21** (the jar is compiled to the 21 release; build with any JDK ≥ 21 — this repo was built with JDK 25).
* **Paper 1.21.x** server (`api-version: 1.21`). Compiled against `paper-api:1.21.11-R0.1-SNAPSHOT`.
* Adventure, MiniMessage, Brigadier and SLF4J are **provided by Paper** — nothing is shaded, so the jar is tiny.

## Building

```bash
./gradlew build
```

The plugin jar lands in `build/libs/euryalus-<version>.jar`. Drop it into your server's
`plugins/` folder. Other plugins declare it as a dependency:

```yaml
# their plugin.yml
depend: [Euryalus]
```

---

## The lifecycle backbone: terminables

Every disposable resource in Euryalus is a `Terminable` (an `AutoCloseable`). The trick
is that modules and plugins are `TerminableConsumer`s: **bind a resource to one and it is
closed automatically when that owner shuts down.** No more leaked listeners or zombie
tasks after a reload.

```java
Events.subscribe(PlayerJoinEvent.class)
      .handler(e -> ...)
      .bindWith(this);   // 'this' = your module/plugin → auto-unregistered on disable
```

---

## Quickstart: a feature plugin

```java
public final class DuelsPlugin extends EuryalusPlugin {

    @Override
    protected void enable() {
        // 1. Register a module (its own lifecycle, auto-cleaned)
        modules().register(new ArenaModule());

        // 2. Expose a service for other plugins
        services().register(DuelService.class, new DuelServiceImpl());

        // 3. Register a command
        commands().register(CommandSpec.create("duel")
            .description("Challenge a player to a duel")
            .permission("duels.use")
            .completer((sender, args) -> Bukkit.getOnlinePlayers().stream().map(Player::getName).toList())
            .handler(ctx -> {
                Player target = Bukkit.getPlayerExact(ctx.arg(0, ""));
                if (target == null) throw new CommandException("<red>Player not found.");
                ctx.reply("<green>Challenging <yellow><name></yellow>!", Text.placeholder("name", target.getName()));
            })
            .build());
    }
}
```

A module looks like this:

```java
public final class ArenaModule extends AbstractModule {

    private final Cooldowns<UUID> joinCooldown = Cooldowns.of(Duration.ofSeconds(3));

    @Override
    public void onEnable() {
        Events.subscribe(PlayerInteractEvent.class)
              .filter(e -> e.getAction().isRightClick())
              .handler(this::onClick)
              .bindWith(this);   // released when the module disables

        Schedulers.sync().every(Duration.ofSeconds(30)).run(task -> announce())
                  .bindWith(this);
    }

    private void onClick(PlayerInteractEvent e) {
        if (!joinCooldown.testAndReset(e.getPlayer().getUniqueId())) return;
        new ArenaMenu().open(e.getPlayer());
    }

    private void announce() { /* ... */ }
}
```

And a menu:

```java
public final class ArenaMenu extends Menu {

    public ArenaMenu() {
        super("<dark_purple>Choose an Arena", 3); // title + rows
    }

    @Override
    protected void build(Player viewer) {
        border(ItemBuilder.of(Material.GRAY_STAINED_GLASS_PANE).name(" ").build());

        setButton(13, Button.of(
            ItemBuilder.of(Material.IRON_SWORD)
                .name("<red>Classic Arena")
                .lore("<gray>First to 5 kills.", "", "<yellow>Click to queue")
                .glow()
                .build(),
            click -> {
                click.player().sendMessage(Text.mini("<green>Queued!"));
                click.close();
            }));
    }
}
```

---

## Subsystem reference

### Commands (`gg.euryalus.command`)
* `CommandSpec.create(name)` → fluent builder: `.aliases`, `.description`, `.permission`,
  `.handler`, `.completer`, `.subcommand`.
* Registered via Paper's modern Brigadier lifecycle — **no `commands:` block in `plugin.yml`**.
* Handlers receive a `CommandContext` (typed arg accessors, `player()`, `reply(...)`).
* Throw `CommandException("<red>...")` to abort with a message.

### Events (`gg.euryalus.event`)
* `Events.subscribe(Type.class)` → `.filter(...)`, `.ignoreCancelled()`, `.expireAfter(n)`,
  `.expireWhen(...)`, `.handler(...)` / `.biHandler(...)`.
* Returns an `EventSubscription` (a `Terminable`). Bind it or close it manually.

### Scheduler (`gg.euryalus.scheduler`)
* `Schedulers.sync()` / `Schedulers.async()` → `.after(ticks|Duration)`, `.every(ticks|Duration)`,
  `.run(Runnable | Consumer<Task>)`.
* The `Task` handle is a `Terminable`; the `Consumer<Task>` form lets a repeating task cancel itself.

### Services (`gg.euryalus.service`)
* `Euryalus.services()` / `plugin.services()` → `register`, `get`, `require`, `isRegistered`, `unregister`.
* Key by an interface; let consumers depend on the contract, not the implementation.

### Config (`gg.euryalus.config`)
* `plugin.config("config.yml")` materialises the file (copying the bundled jar resource if present),
  keeps its defaults available, and offers `getString/Int/Bool/Double`, `getComponent`, `getComponentList`,
  `set`, `save`, `reload`, and `raw()` for anything else.

### Text (`gg.euryalus.text`)
* `Text.mini("<green>hi")`, `Text.mini(str, Text.placeholder("k", v))`, `Text.item(...)` (non-italic for GUIs),
  `Text.legacy("&ahi")`, `Text.plain(component)`, `Text.serialize(component)`.

### Diagnostics
* `/euryalus` (alias `/eury`, permission `euryalus.command`) — core version, server version, service count.
* `/euryalus services` — list registered services (`euryalus.command.services`).

---

## Design principles

1. **Baremetal.** The core never implements gameplay. If a feature is game-specific, it belongs in a plugin.
2. **Nothing leaks.** Every resource is a terminable bound to a lifecycle. Reloads are clean.
3. **Provided, not shaded.** We compile against what Paper already ships, so the jar stays small and there are no version clashes.
4. **Modern Paper.** Brigadier commands, Adventure text, lifecycle events — no deprecated `CommandExecutor`/legacy color codes in the API surface.
5. **Sealed wiring, open hooks.** `onEnable`/`onDisable` are final so the framework always runs; you override `enable()`/`disable()`.
