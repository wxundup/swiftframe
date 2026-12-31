package swiftframe;

import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The switches in Sodium's video settings. Only loaded by Sodium itself. */
public final class SodiumPage implements ConfigEntryPoint {
	@Override
	public void registerConfigLate(ConfigBuilder builder) {
		var group = builder.createOptionGroup();
		for (Opt o : Opt.available()) {
			group.addOption(builder.createBooleanOption(ResourceLocation.fromNamespaceAndPath("swiftframe", o.key()))
				.setName(Component.literal(o.title))
				.setTooltip(Component.literal(o.about))
				.setDefaultValue(true)
				.setStorageHandler(Opt::save)
				.setBinding(v -> o.on = v, () -> o.on));
		}
		builder.registerOwnModOptions().addPage(builder.createOptionPage().setName(Component.literal("Optimizations")).addOptionGroup(group));
	}
}
