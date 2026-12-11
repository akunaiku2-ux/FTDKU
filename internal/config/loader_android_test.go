package config

import (
	"os"
	"path/filepath"
	"testing"

	"github.com/spf13/pflag"
)

func androidLoaderForTest(t *testing.T, values map[string]string) (*Loader, *pflag.FlagSet) {
	t.Helper()
	loader := newLoader(func(key string) (string, bool) {
		value, ok := values[key]
		return value, ok
	}, func() (string, error) {
		t.Fatal("Android config lookup must not resolve a home directory")
		return "", nil
	})
	flags := pflag.NewFlagSet("android-test", pflag.ContinueOnError)
	loader.RegisterFlags(flags)
	return loader, flags
}

func TestAndroidConfigPathUsesOnlyProfileFilesDirectory(t *testing.T) {
	filesDir := t.TempDir()
	profileRoot := filepath.Join(filesDir, "profiles", "work-a")
	if err := os.MkdirAll(profileRoot, 0o700); err != nil {
		t.Fatal(err)
	}
	configPath := filepath.Join(profileRoot, "config.toml")
	if err := os.WriteFile(configPath, []byte("[database]\nurl='postgres://localhost/test'\n"), 0o600); err != nil {
		t.Fatal(err)
	}
	loader, flags := androidLoaderForTest(t, map[string]string{
		"TELDRIVE_ANDROID_MODE": "1",
		"TELDRIVE_ANDROID_FILES_DIR": filesDir,
		"TELDRIVE_ANDROID_PROFILE_ID": "work-a",
	})
	got, err := loader.resolveConfigPath(flags)
	if err != nil {
		t.Fatal(err)
	}
	if got != configPath {
		t.Fatalf("Android config path = %q, want %q", got, configPath)
	}
}

func TestAndroidConfigPathRejectsTraversalAndRelativePaths(t *testing.T) {
	filesDir := t.TempDir()
	for _, test := range []struct {
		name   string
		profile string
		config  string
	}{
		{name: "profile traversal", profile: "../other"},
		{name: "relative config", profile: "valid", config: "config.toml"},
		{name: "outside config", profile: "valid", config: filepath.Join(filesDir, "outside.toml")},
	} {
		t.Run(test.name, func(t *testing.T) {
				values := map[string]string{
					"TELDRIVE_ANDROID_MODE": "1",
					"TELDRIVE_ANDROID_FILES_DIR": filesDir,
					"TELDRIVE_ANDROID_PROFILE_ID": test.profile,
				}
				loader, flags := androidLoaderForTest(t, values)
				if test.config != "" {
					if err := flags.Set("config", test.config); err != nil {
						t.Fatal(err)
					}
				}
				if _, err := loader.resolveConfigPath(flags); err == nil {
					t.Fatal("unsafe Android config path was accepted")
				}
		})
	}
}

func TestAndroidConfigPathRequiresAbsoluteFilesDirectory(t *testing.T) {
	loader, flags := androidLoaderForTest(t, map[string]string{
		"TELDRIVE_ANDROID_MODE": "1",
		"TELDRIVE_ANDROID_FILES_DIR": "relative/files",
		"TELDRIVE_ANDROID_PROFILE_ID": "profile",
	})
	if _, err := loader.resolveConfigPath(flags); err == nil {
		t.Fatal("relative Android files directory was accepted")
	}
}
