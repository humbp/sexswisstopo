package org.hwyl.sexytopo.control.sketch;

import java.util.ArrayList;
import java.util.List;
import org.hwyl.sexytopo.control.preferences.SketchPreferences;
import org.hwyl.sexytopo.control.sync.SurveySnapshot;
import org.hwyl.sexytopo.model.sketch.CustomSymbol;
import org.json.JSONArray;
import org.json.JSONException;

/** The symbols the user has drawn, kept in the sketch preferences, and the one in use. */
public final class CustomSymbolLibrary {

    private CustomSymbolLibrary() {}

    public static List<CustomSymbol> load() {
        List<CustomSymbol> symbols = new ArrayList<>();
        String stored = SketchPreferences.getCustomSymbolsJson();
        if (stored.isEmpty()) {
            return symbols;
        }
        try {
            JSONArray array = new JSONArray(stored);
            for (int i = 0; i < array.length(); i++) {
                symbols.add(CustomSymbol.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException | IllegalArgumentException e) {
            // a library that can't be read is treated as empty, and replaced by the next save
            return new ArrayList<>();
        }
        return symbols;
    }

    private static void save(List<CustomSymbol> symbols) {
        JSONArray array = new JSONArray();
        try {
            for (CustomSymbol symbol : symbols) {
                array.put(symbol.toJson());
            }
        } catch (JSONException e) {
            return;
        }
        SketchPreferences.setCustomSymbolsJson(array.toString());
    }

    /** Add a symbol to the library and make it the one in use. */
    public static void add(CustomSymbol symbol) {
        List<CustomSymbol> symbols = load();
        symbols.add(symbol);
        save(symbols);
        SketchPreferences.setSelectedCustomSymbolId(symbol.getId());
    }

    /** Add the symbols of another tablet's library that this one lacks. */
    public static void mergeIn(List<CustomSymbol> theirs) {
        List<CustomSymbol> mine = load();
        List<CustomSymbol> merged = SurveySnapshot.mergeSymbols(mine, theirs);
        if (merged.size() != mine.size()) {
            save(merged);
        }
    }

    public static void remove(String id) {
        List<CustomSymbol> symbols = load();
        symbols.removeIf(symbol -> symbol.getId().equals(id));
        save(symbols);
    }

    public static void select(String id) {
        SketchPreferences.setSelectedCustomSymbolId(id);
    }

    /** The symbol in use: the one chosen, or the first if that has gone. Null if there are none. */
    public static CustomSymbol getSelected() {
        List<CustomSymbol> symbols = load();
        String selectedId = SketchPreferences.getSelectedCustomSymbolId();
        for (CustomSymbol symbol : symbols) {
            if (symbol.getId().equals(selectedId)) {
                return symbol;
            }
        }
        return symbols.isEmpty() ? null : symbols.get(0);
    }
}
