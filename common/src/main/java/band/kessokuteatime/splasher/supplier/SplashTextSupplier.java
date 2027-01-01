package band.kessokuteatime.splasher.supplier;

import band.kessokuteatime.splasher.Splasher;
import band.kessokuteatime.splasher.config.SplasherConfig;
import band.kessokuteatime.splasher.loader.SplashTextLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.util.SpecialDates;

import java.nio.file.Path;
import java.time.MonthDay;
import java.util.List;
import java.util.Locale;

public final class SplashTextSupplier {
	// Vanilla drops this line while loading splashes.txt (it matches the
	// hardcoded hash check in SplashManager), so it is never part of the
	// vanilla list handed to us and has no splash.minecraft.<index> key.
	// It only enters the pool when the user opts in via showHiddenSplash.
	static final String HIDDEN_SPLASH =
			"This message will never appear on the splash screen, isn't that weird?";
	private static final String HIDDEN_SPLASH_KEY = "splash.splasher.hidden";

	private static final RandomSource RANDOM = RandomSource.createThreadLocalInstance();
	private static int lastRandomIndex = -1;

	private SplashTextSupplier() {
	}

	public static Component getSplash(User user, List<Component> vanillaSplashes) {
		SplasherConfig config = Splasher.config();
		SplasherConfig.Source source = config.texts.source;

		List<Component> vanilla = source.vanilla() ? vanillaSplashes : List.of();
		List<String> custom = source.custom() ? loadCustomSplashes(config) : List.of();
		// The hidden splash gets its own slot after the vanilla entries so
		// vanilla indices (and their splash.minecraft.<index> keys) stay
		// exactly as they are when the option is off.
		boolean includeHidden = config.texts.showHiddenSplash && !vanilla.isEmpty();
		int poolSize = vanilla.size() + (includeHidden ? 1 : 0) + custom.size();
		if (poolSize == 0) {
			if (shouldLogDebug(config)) {
				Splasher.LOGGER.warn("No splash texts are available for source {}.", source);
			}
			return null;
		}

		if (config.festivalsEnabled) {
			Component specialSplash = getSpecialSplash(user, poolSize, config.followsClientLanguage);
			if (specialSplash != null) {
				return specialSplash;
			}
		}

		int randomIndex = nextRandomIndex(poolSize);
		if (randomIndex < vanilla.size()) {
			if (config.followsClientLanguage) {
				return Splasher.createTranslatedSplash("splash.minecraft." + randomIndex);
			}
			return Splasher.formatSplash(vanilla.get(randomIndex));
		}

		if (includeHidden && randomIndex == vanilla.size()) {
			return config.followsClientLanguage
					? Splasher.createTranslatedSplash(HIDDEN_SPLASH_KEY)
					: Splasher.createLiteralSplash(HIDDEN_SPLASH);
		}

		return Splasher.createLiteralSplash(
				custom.get(randomIndex - vanilla.size() - (includeHidden ? 1 : 0)));
	}

	private static List<String> loadCustomSplashes(SplasherConfig config) {
		Minecraft minecraft = Minecraft.getInstance();
		String language = config.followsClientLanguage
				? minecraft.getLanguageManager().getSelected()
				: "en_us";
		Path path = minecraft.gameDirectory.toPath()
				.resolve("config")
				.resolve(Splasher.ID)
				.resolve(language + ".txt");
		return new SplashTextLoader(path).load();
	}

	private static Component getSpecialSplash(User user, int poolSize, boolean translate) {
		MonthDay today = SpecialDates.dayNow();
		if (today.equals(SpecialDates.CHRISTMAS)) {
			return special("festival.splasher.x_mas", "Merry X-mas!", translate);
		}
		if (today.equals(SpecialDates.NEW_YEAR)) {
			return special("festival.splasher.new_year", "Happy new year!", translate);
		}
		if (today.equals(SpecialDates.HALLOWEEN)) {
			return special("festival.splasher.halloween", "OOoooOOOoooo! Spooky!", translate);
		}
		if (user != null && RANDOM.nextInt(poolSize) == 42) {
			String playerName = user.getName().toUpperCase(Locale.ROOT);
			return translate
					? Splasher.createTranslatedSplash("festival.splasher.is_you", playerName)
					: Splasher.createLiteralSplash(playerName + " IS YOU");
		}
		return null;
	}

	private static Component special(String key, String fallback, boolean translate) {
		return translate
				? Splasher.createTranslatedSplash(key)
				: Splasher.createLiteralSplash(fallback);
	}

	private static int nextRandomIndex(int size) {
		if (size == 1) {
			lastRandomIndex = 0;
			return 0;
		}

		int index = RANDOM.nextInt(size);
		if (index == lastRandomIndex) {
			index = (index + 1 + RANDOM.nextInt(size - 1)) % size;
		}
		lastRandomIndex = index;
		return index;
	}

	private static boolean shouldLogDebug(SplasherConfig config) {
		return config.debugInfoEnabled && config.texts.randomRate != SplasherConfig.RandomRate.JEB;
	}
}
