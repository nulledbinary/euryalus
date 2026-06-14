package gg.euryalus.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

/**
 * Helpers for turning strings into Adventure {@link Component}s and back.
 *
 * <p>The preferred input format is <a href="https://docs.advntr.dev/minimessage/format.html">MiniMessage</a>
 * (e.g. {@code "<green>Hello <bold>world"}). Legacy ampersand codes are supported for
 * compatibility with older configs.</p>
 */
public final class Text {

    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private Text() {
    }

    /**
     * Parses MiniMessage markup into a component.
     *
     * @param miniMessage the markup
     * @return the parsed component
     */
    @NotNull
    public static Component mini(@NotNull String miniMessage) {
        return MINI.deserialize(miniMessage);
    }

    /**
     * Parses MiniMessage markup, resolving the supplied placeholders/tags.
     *
     * @param miniMessage the markup
     * @param resolvers   tag resolvers (see {@link #placeholder(String, Object)})
     * @return the parsed component
     */
    @NotNull
    public static Component mini(@NotNull String miniMessage, @NotNull TagResolver... resolvers) {
        return MINI.deserialize(miniMessage, resolvers);
    }

    /**
     * Parses MiniMessage markup intended for display on items or in menus, where
     * Minecraft otherwise forces italics. The result is explicitly non-italic.
     *
     * @param miniMessage the markup
     * @param resolvers   tag resolvers
     * @return the parsed, non-italic component
     */
    @NotNull
    public static Component item(@NotNull String miniMessage, @NotNull TagResolver... resolvers) {
        return mini(miniMessage, resolvers).decoration(TextDecoration.ITALIC, false);
    }

    /**
     * Builds a simple {@code <key>} → value placeholder resolver for use with
     * {@link #mini(String, TagResolver...)}.
     *
     * @param key   the placeholder name (without angle brackets)
     * @param value the replacement; rendered via {@link String#valueOf(Object)}
     * @return a tag resolver
     */
    @NotNull
    public static TagResolver placeholder(@NotNull String key, @NotNull Object value) {
        return Placeholder.parsed(key, String.valueOf(value));
    }

    /**
     * Parses legacy ampersand-coded text (e.g. {@code "&aHello"}).
     *
     * @param legacy the legacy string
     * @return the parsed component
     */
    @NotNull
    public static Component legacy(@NotNull String legacy) {
        return LEGACY.deserialize(legacy);
    }

    /**
     * Renders a component to plain, unformatted text.
     *
     * @param component the component
     * @return the plain text content
     */
    @NotNull
    public static String plain(@NotNull Component component) {
        return PLAIN.serialize(component);
    }

    /**
     * Serializes a component back to MiniMessage markup.
     *
     * @param component the component
     * @return the markup string
     */
    @NotNull
    public static String serialize(@NotNull Component component) {
        return MINI.serialize(component);
    }
}
