package com.virus.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.virus.config.Severity;
import com.virus.config.ValidationIssue;
import com.virus.config.ValidationReport;
import com.virus.map.MapService;
import java.util.Arrays;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** Shared helpers for the {@code /virus} commands. */
final class CommandSupport {
	private CommandSupport() {
	}

	static void info(CommandSourceStack source, String text) {
		source.sendSuccess(() -> Component.literal(text), false);
	}

	static void colored(CommandSourceStack source, String text, ChatFormatting color) {
		source.sendSuccess(() -> Component.literal(text).withStyle(color), false);
	}

	static int result(CommandContext<CommandSourceStack> ctx, MapService.EditResult result) {
		if (result.success()) {
			colored(ctx.getSource(), result.message(), ChatFormatting.GREEN);
			return 1;
		}
		ctx.getSource().sendFailure(Component.literal(result.message()));
		return 0;
	}

	static void report(CommandSourceStack source, ValidationReport report, String okSummary, String errorSummary) {
		for (ValidationIssue issue : report.issues()) {
			colored(source, issue.describe(), issue.severity() == Severity.ERROR ? ChatFormatting.RED : ChatFormatting.YELLOW);
		}
		colored(source, report.hasErrors() ? errorSummary : okSummary, report.hasErrors() ? ChatFormatting.RED : ChatFormatting.GREEN);
	}

	static <E extends Enum<E>> SuggestionProvider<CommandSourceStack> suggestEnum(Class<E> type) {
		return (ctx, builder) -> SharedSuggestionProvider.suggest(
				Arrays.stream(type.getEnumConstants()).map(constant -> constant.name().toLowerCase()), builder);
	}

	static SuggestionProvider<CommandSourceStack> suggest(Function<CommandContext<CommandSourceStack>, Stream<String>> values) {
		return (ctx, builder) -> SharedSuggestionProvider.suggest(values.apply(ctx), builder);
	}

	static <E extends Enum<E>> E parseEnum(Class<E> type, String text) {
		for (E constant : type.getEnumConstants()) {
			if (constant.name().equalsIgnoreCase(text)) {
				return constant;
			}
		}
		return null;
	}
}
