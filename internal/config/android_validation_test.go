package config

import (
	"path/filepath"
	"testing"
)

func TestValidateAndroidSandboxAcceptsProfileAndCachePaths(t *testing.T) {
	filesDir := t.TempDir()
	cacheDir := t.TempDir()
	profileID := "profile-a"
	cfg := validTestConfig()
	cfg.Telegram.LocalRoot = filepath.Join(filesDir, "profiles", profileID, "telegram")
	cfg.Cache.Images.Directory = filepath.Join(cacheDir, "images")
	cfg.Cache.Disk.Directory = filepath.Join(cacheDir, "disk")
	cfg.HTTP.Address = "127.0.0.1:8091"
	lookup := func(key string) (string, bool) {
		values := map[string]string{
			"TELDRIVE_ANDROID_FILES_DIR": filesDir,
			"TELDRIVE_ANDROID_CACHE_DIR": cacheDir,
			"TELDRIVE_ANDROID_PROFILE_ID": profileID,
		}
		value, ok := values[key]
		return value, ok
	}
	if err := validateAndroidSandbox(cfg, lookup); err != nil {
		t.Fatal(err)
	}
}

func TestValidateAndroidSandboxRejectsRelativeOrEscapingPaths(t *testing.T) {
	filesDir := t.TempDir()
	cacheDir := t.TempDir()
	cfg := validTestConfig()
	cfg.Telegram.LocalRoot = "./var/local-telegram"
	cfg.Cache.Images.Directory = filepath.Join(cacheDir, "images")
	lookup := func(key string) (string, bool) {
		values := map[string]string{
			"TELDRIVE_ANDROID_FILES_DIR": filesDir,
			"TELDRIVE_ANDROID_CACHE_DIR": cacheDir,
			"TELDRIVE_ANDROID_PROFILE_ID": "profile-a",
		}
		value, ok := values[key]
		return value, ok
	}
	if err := validateAndroidSandbox(cfg, lookup); err == nil {
		t.Fatal("relative local storage path was accepted")
	}

	cfg.Telegram.LocalRoot = filepath.Join(filesDir, "profiles", "profile-a", "telegram")
	cfg.Cache.Images.Directory = filepath.Join(cacheDir, "..", "outside")
	if err := validateAndroidSandbox(cfg, lookup); err == nil {
		t.Fatal("cache path outside cacheDir was accepted")
	}
}

func TestValidateAndroidSandboxRequiresExplicitLanOptIn(t *testing.T) {
	filesDir := t.TempDir()
	cacheDir := t.TempDir()
	cfg := validTestConfig()
	cfg.Telegram.LocalRoot = filepath.Join(filesDir, "profiles", "profile-a", "telegram")
	cfg.Cache.Images.Directory = filepath.Join(cacheDir, "images")
	cfg.HTTP.Address = "0.0.0.0:8091"
	lookup := func(key string) (string, bool) {
		values := map[string]string{
			"TELDRIVE_ANDROID_FILES_DIR": filesDir,
			"TELDRIVE_ANDROID_CACHE_DIR": cacheDir,
			"TELDRIVE_ANDROID_PROFILE_ID": "profile-a",
			"TELDRIVE_ANDROID_LAN_SHARING": "0",
		}
		value, ok := values[key]
		return value, ok
	}
	if err := validateAndroidSandbox(cfg, lookup); err == nil {
		t.Fatal("wildcard listener accepted without LAN opt-in")
	}
	lookup = func(key string) (string, bool) {
		if key == "TELDRIVE_ANDROID_LAN_SHARING" {
			return "1", true
		}
		return map[string]string{
			"TELDRIVE_ANDROID_FILES_DIR": filesDir,
			"TELDRIVE_ANDROID_CACHE_DIR": cacheDir,
			"TELDRIVE_ANDROID_PROFILE_ID": "profile-a",
		}[key], key == "TELDRIVE_ANDROID_FILES_DIR" || key == "TELDRIVE_ANDROID_CACHE_DIR" || key == "TELDRIVE_ANDROID_PROFILE_ID"
	}
	if err := validateAndroidSandbox(cfg, lookup); err != nil {
		t.Fatalf("explicit LAN opt-in rejected: %v", err)
	}
}
