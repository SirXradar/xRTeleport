package com.sirxradar.xrteleport.service;

import com.sirxradar.xrteleport.config.Messages;
import com.sirxradar.xrteleport.config.ModuleId;
import com.sirxradar.xrteleport.config.Settings;
import com.sirxradar.xrteleport.module.XrModule;
import com.sirxradar.xrteleport.util.Text;
import com.sirxradar.xrteleport.xRTeleprt;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Native Paper dialogs for request handling.
 *
 * <p>Dialogs use local click callbacks, so no registry bootstrapping or global
 * custom-click listener is needed. Callbacks re-check that the request is still
 * live before mutating state, which makes stale dialog windows harmless.</p>
 */
public final class DialogService implements XrModule, RequestService.IncomingNotifier {

    private final xRTeleprt plugin;
    private final Settings settings;
    private final Messages messages;
    private final RequestService requests;
    private volatile boolean active;

    public DialogService(
            final @NotNull xRTeleprt plugin,
            final @NotNull Settings settings,
            final @NotNull Messages messages,
            final @NotNull RequestService requests
    ) {
        this.plugin = plugin;
        this.settings = settings;
        this.messages = messages;
        this.requests = requests;
    }

    @Override
    public @NotNull ModuleId id() {
        return ModuleId.DIALOGS;
    }

    @Override
    public void enable() {
        this.active = true;
    }

    @Override
    public void disable() {
        this.active = false;
    }

    public boolean active() {
        return this.active;
    }

    @Override
    public boolean notifyIncoming(final @NotNull Player target, final @NotNull TeleportRequest request) {
        if (!this.active || !this.settings.dialogs().incomingRequest()) {
            return false;
        }
        final String bodyKey = request.type() == TeleportRequest.RequestType.TPA_HERE
                ? "dialog.request-body-here"
                : "dialog.request-body";
        final var sender = Text.p("sender", request.senderName());
        final var seconds = Text.p("seconds", request.remainingSeconds());

        final Dialog dialog = Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(this.messages.component(target, "dialog.request-title"))
                        .body(List.of(DialogBody.plainMessage(this.messages.component(target, bodyKey, sender, seconds))))
                        .canCloseWithEscape(true)
                        .build())
                .type(DialogType.confirmation(
                        ActionButton.builder(this.messages.component(target, "dialog.request-yes"))
                                .tooltip(this.messages.component(target, "dialog.request-yes-tooltip"))
                                .width(150)
                                .action(DialogAction.customClick((response, audience) -> {
                                    if (audience instanceof Player player) {
                                        player.getScheduler().run(this.plugin, task -> {
                                            if (this.active) {
                                                this.requests.accept(player, request);
                                            }
                                        }, null);
                                    }
                                }, ClickCallback.Options.builder()
                                        .uses(1)
                                        .lifetime(Duration.ofMinutes(5))
                                        .build()))
                                .build(),
                        ActionButton.builder(this.messages.component(target, "dialog.request-no"))
                                .tooltip(this.messages.component(target, "dialog.request-no-tooltip"))
                                .width(150)
                                .action(DialogAction.customClick((response, audience) -> {
                                    if (audience instanceof Player player) {
                                        player.getScheduler().run(this.plugin, task -> {
                                            if (this.active) {
                                                this.requests.deny(player, request);
                                            }
                                        }, null);
                                    }
                                }, ClickCallback.Options.builder()
                                        .uses(1)
                                        .lifetime(Duration.ofMinutes(5))
                                        .build()))
                                .build()
                )));

        target.showDialog(dialog);
        return true;
    }

    public boolean showPicker(final @NotNull Player target, final @NotNull List<TeleportRequest> pending) {
        if (!this.active || !this.settings.dialogs().requestPicker()) {
            return false;
        }
        if (pending.isEmpty()) {
            this.messages.send(target, "dialog.picker-empty");
            return true;
        }

        final List<ActionButton> buttons = new ArrayList<>(pending.size() * 2);
        for (final TeleportRequest request : pending) {
            final var sender = Text.p("sender", request.senderName());
            buttons.add(ActionButton.builder(this.messages.component(target, "dialog.picker-accept", sender))
                    .tooltip(this.messages.component(target, "dialog.picker-accept-tooltip", sender))
                    .width(220)
                    .action(DialogAction.customClick((response, audience) -> {
                        if (audience instanceof Player player) {
                            player.getScheduler().run(this.plugin, task -> {
                                if (this.active) {
                                    this.requests.accept(player, request);
                                }
                            }, null);
                        }
                    }, ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build()))
                    .build());
            buttons.add(ActionButton.builder(this.messages.component(target, "dialog.picker-deny", sender))
                    .tooltip(this.messages.component(target, "dialog.picker-deny-tooltip", sender))
                    .width(220)
                    .action(DialogAction.customClick((response, audience) -> {
                        if (audience instanceof Player player) {
                            player.getScheduler().run(this.plugin, task -> {
                                if (this.active) {
                                    this.requests.deny(player, request);
                                }
                            }, null);
                        }
                    }, ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build()))
                    .build());
        }

        final Dialog dialog = Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(this.messages.component(target, "dialog.picker-title"))
                        .body(List.of(DialogBody.plainMessage(this.messages.component(target, "dialog.picker-body",
                                Text.p("count", pending.size())))))
                        .canCloseWithEscape(true)
                        .build())
                .type(DialogType.multiAction(buttons).build()));
        target.showDialog(dialog);
        return true;
    }

}
