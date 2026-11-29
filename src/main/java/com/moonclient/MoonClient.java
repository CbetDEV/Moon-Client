package com.moonclient;

import com.moonclient.modules.*;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.item.Items;

public class MoonClient extends MeteorAddon {
    public static final Category CATEGORY = new Category("MoonClient", Items.END_CRYSTAL.getDefaultStack());

    @Override
    public void onInitialize() {
        Modules.get().add(new MoonTotem());
        Modules.get().add(new MoonCrystal());
        Modules.get().add(new MoonFlight());
        Modules.get().add(new MoonSurround());
        Modules.get().add(new MoonKillAura());
        Modules.get().add(new MoonAnchorAura());
        Modules.get().add(new MoonAntiPop());
        Modules.get().add(new MoonRestock());
        Modules.get().add(new MoonAutoEZ());
    }

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(CATEGORY);
    }

    @Override
    public String getPackage() {
        return "com.moonclient";
    }
}



