package ru.eclipse.client.module.setting;

import java.util.Arrays;
import java.util.List;

public class ModeSetting extends Setting<String> {
    private final List<String> modes;
    private final String[] modesArray;

    public ModeSetting(String name, String description, String defaultMode, String... modes) {
        super(name, description, defaultMode);
        this.modes = Arrays.asList(modes);
        this.modesArray = modes != null ? modes.clone() : new String[0];
    }

    public List<String> getModes() {
        return modes;
    }

    public String[] getModesArray() {
        return modesArray;
    }

    public boolean is(String mode) {
        return value != null && value.equalsIgnoreCase(mode);
    }

    public int getSelectedIndex() {
        if (modes.isEmpty() || value == null) return 0;
        for (int i = 0; i < modesArray.length; i++) {
            if (modesArray[i].equalsIgnoreCase(value)) {
                return i;
            }
        }
        return 0;
    }

    public void setIndex(int index) {
        if (modesArray.length == 0) return;
        int clamped = Math.max(0, Math.min(modesArray.length - 1, index));
        setValue(modesArray[clamped]);
    }

    public void cycle() {
        if (modes.isEmpty()) return;
        int index = getSelectedIndex();
        int next = (index + 1) % modes.size();
        setValue(modes.get(next));
    }
}
