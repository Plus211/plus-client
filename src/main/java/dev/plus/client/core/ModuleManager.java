package dev.plus.client.core;

import dev.plus.client.modules.AdvancedModules;
import dev.plus.client.modules.CombatModules;
import dev.plus.client.modules.Descriptions;
import dev.plus.client.modules.DonutModules;
import dev.plus.client.modules.EspModules;
import dev.plus.client.modules.HudModules;
import dev.plus.client.modules.PvpModules;
import dev.plus.client.modules.UtilityModules;
import dev.plus.client.modules.VisualModules;

import java.util.ArrayList;
import java.util.List;

public class ModuleManager {
    public final List<Module> all = new ArrayList<>();

    public ModuleManager() {
        all.addAll(CombatModules.create());
        all.addAll(PvpModules.create());
        all.addAll(AdvancedModules.create());
        all.addAll(UtilityModules.create());
        all.addAll(EspModules.create());
        all.addAll(DonutModules.create());
        all.addAll(VisualModules.create());
        all.addAll(HudModules.create());
        for (Module m : all) m.desc = Descriptions.get(m.name);
    }

    public List<Module> of(Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : all) if (m.category == c) out.add(m);
        return out;
    }

    public Module get(String name) {
        for (Module m : all) if (m.name.equals(name)) return m;
        return null;
    }
}
