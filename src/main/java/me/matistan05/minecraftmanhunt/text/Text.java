package me.matistan05.minecraftmanhunt.text;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

public final class Text {
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private Text() {
    }

    public static Component of(String template, TagResolver... args) {
        return MINI_MESSAGE.deserialize(template, args);
    }

    public static void send(Audience audience, String template, TagResolver... args) {
        audience.sendMessage(of(template, args));
    }

    public static TagResolver arg(String name, Object value) {
        return Placeholder.unparsed(name, String.valueOf(value));
    }
}
