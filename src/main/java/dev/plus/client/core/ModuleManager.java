package dev.plus.client.core;

import dev.plus.client.modules.CombatModules;
import dev.plus.client.modules.DonutModules;
import dev.plus.client.modules.VisualModules;

import java.util.ArrayList;
import java.util.List;

public class ModuleManager {
    public final List<Module> all = new ArrayList<>();

    public ModuleManager() {
        all.addAll(CombatModules.create());
        all.addAll(DonutModules.create());
        all.addAll(VisualModules.create());
    }

    public List<Module> of(Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : all) if (m.category == c) out.add(m);
        return out;
    }
}
