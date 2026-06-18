package com.stockbucks.other;

import com.stockbucks.core.simulation.MarketMode;
import com.stockbucks.core.simulation.User;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;

public class SaveManager {
    private static final String SAVE_ROOT = "main/com/stockbucks/data/data/saves";
    private static final String LEGACY_SAVE_DIR = "saves";

    private SaveManager() {
    }

    public static boolean saveGame(User user, int dayIndex, String saveName) {
        return saveGame(user, dayIndex, saveName, MarketMode.HISTORY);
    }

    public static boolean saveGame(User user, int dayIndex, String saveName, MarketMode marketMode) {
        return saveData(new SaveData(user, dayIndex, saveName, marketMode));
    }

    public static boolean saveData(SaveData saveData) {
        if (saveData == null) {
            return false;
        }

        File dir = modeDirectory(saveData.getMarketMode());
        if (!dir.exists() && !dir.mkdirs()) {
            return false;
        }

        String fileName = ensureDatExtension(sanitizeFileName(saveData.getSaveName()));
        File file = new File(dir, fileName);
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(file))) {
            oos.writeObject(saveData);
            System.out.println("存檔成功：" + file.getAbsolutePath());
            return true;
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }

    public static SaveData loadGame(String fileName) {
        SaveData fromModeFolders = loadFromAllModeFolders(fileName);
        if (fromModeFolders != null) {
            return fromModeFolders;
        }
        return readSave(new File(LEGACY_SAVE_DIR, safeBaseName(fileName)));
    }

    public static SaveData loadGame(MarketMode mode, String fileName) {
        SaveData fromModeFolder = readSave(new File(modeDirectory(mode), safeBaseName(fileName)));
        if (fromModeFolder != null) {
            return fromModeFolder;
        }

        SaveData legacy = readSave(new File(LEGACY_SAVE_DIR, safeBaseName(fileName)));
        if (legacy != null && legacy.getMarketMode() == normalizeMode(mode)) {
            return legacy;
        }
        return null;
    }

    public static boolean deleteGame(String fileName) {
        String safeName = safeBaseName(fileName);
        for (MarketMode mode : MarketMode.values()) {
            File file = new File(modeDirectory(mode), safeName);
            if (file.exists() && file.isFile()) {
                return file.delete();
            }
        }

        File legacy = new File(LEGACY_SAVE_DIR, safeName);
        return legacy.exists() && legacy.isFile() && legacy.delete();
    }

    public static boolean deleteGame(MarketMode mode, String fileName) {
        String safeName = safeBaseName(fileName);
        File file = new File(modeDirectory(mode), safeName);
        if (file.exists() && file.isFile()) {
            return file.delete();
        }

        File legacy = new File(LEGACY_SAVE_DIR, safeName);
        SaveData legacyData = readSave(legacy);
        return legacyData != null && legacyData.getMarketMode() == normalizeMode(mode) && legacy.delete();
    }

    public static List<String> getSaveFiles() {
        List<String> saveList = new ArrayList<>();
        for (MarketMode mode : MarketMode.values()) {
            addModeFiles(saveList, mode);
        }
        addLegacyFiles(saveList, null);
        return saveList;
    }

    public static List<String> getSaveFiles(MarketMode mode) {
        List<String> saveList = new ArrayList<>();
        addModeFiles(saveList, normalizeMode(mode));
        addLegacyFiles(saveList, normalizeMode(mode));
        return saveList;
    }

    public static String getModeFolderName(MarketMode mode) {
        return switch (normalizeMode(mode)) {
            case REALTIME -> "realtime";
            case HISTORY -> "history";
            case AI_RANDOM -> "game";
        };
    }

    private static void addModeFiles(List<String> saveList, MarketMode mode) {
        File dir = modeDirectory(mode);
        File[] files = dir.listFiles((d, name) -> name.endsWith(".dat"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            saveList.add(file.getName());
        }
    }

    private static void addLegacyFiles(List<String> saveList, MarketMode mode) {
        File dir = new File(LEGACY_SAVE_DIR);
        File[] files = dir.listFiles((d, name) -> name.endsWith(".dat"));
        if (files == null) {
            return;
        }

        for (File file : files) {
            SaveData saveData = readSave(file);
            if (saveData == null) {
                continue;
            }
            if (mode == null || saveData.getMarketMode() == mode) {
                saveList.add(file.getName());
            }
        }
    }

    private static SaveData loadFromAllModeFolders(String fileName) {
        String safeName = safeBaseName(fileName);
        for (MarketMode mode : MarketMode.values()) {
            SaveData saveData = readSave(new File(modeDirectory(mode), safeName));
            if (saveData != null) {
                return saveData;
            }
        }
        return null;
    }

    private static SaveData readSave(File file) {
        if (file == null || !file.exists() || !file.isFile()) {
            return null;
        }

        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            return (SaveData) ois.readObject();
        } catch (IOException | ClassNotFoundException e) {
            e.printStackTrace();
            return null;
        }
    }

    private static File modeDirectory(MarketMode mode) {
        return new File(SAVE_ROOT, getModeFolderName(mode));
    }

    private static MarketMode normalizeMode(MarketMode mode) {
        return mode == null ? MarketMode.HISTORY : mode;
    }

    private static String ensureDatExtension(String value) {
        return value.endsWith(".dat") ? value : value + ".dat";
    }

    private static String sanitizeFileName(String value) {
        String fallback = "stockbucks-save";
        String name = value == null || value.trim().isEmpty() ? fallback : value.trim();
        return name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private static String safeBaseName(String fileName) {
        return new File(ensureDatExtension(sanitizeFileName(fileName))).getName();
    }
}
