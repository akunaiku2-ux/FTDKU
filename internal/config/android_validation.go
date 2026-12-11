package config

import (
	"fmt"
	"net"
	"net/netip"
	"path/filepath"
	"strings"
)

func validateAndroidSandbox(cfg Config, lookup func(string) (string, bool)) error {
	filesDir, filesOK := lookup("TELDRIVE_ANDROID_FILES_DIR")
	cacheDir, cacheOK := lookup("TELDRIVE_ANDROID_CACHE_DIR")
	profileID, profileOK := lookup("TELDRIVE_ANDROID_PROFILE_ID")
	if !filesOK || !filepath.IsAbs(filesDir) || !cacheOK || !filepath.IsAbs(cacheDir) || !profileOK || profileID == "" || filepath.Base(profileID) != profileID || profileID == "." || profileID == ".." || strings.ContainsAny(profileID, `/\\`) {
		return fmt.Errorf("%w: Android files/cache directories and a safe profile ID are required", ErrInvalid)
	}
	profileRoot := filepath.Join(filesDir, "profiles", profileID)
	if err := requirePathWithin("telegram.local-root", profileRoot, cfg.Telegram.LocalRoot, false); err != nil {
		return err
	}
	if err := requirePathWithin("cache.images.directory", cacheDir, cfg.Cache.Images.Directory, true); err != nil {
		return err
	}
	if err := requirePathWithin("cache.disk.directory", cacheDir, cfg.Cache.Disk.Directory, true); err != nil {
		return err
	}
	if err := requirePathWithin("logging.log-file", cacheDir, cfg.Logging.LogFile, true); err != nil {
		return err
	}
	if len(cfg.Uploads.LocalImportRoots) != 0 {
		return fmt.Errorf("%w: local import roots are disabled in Android mode", ErrInvalid)
	}

	host, _, err := net.SplitHostPort(cfg.HTTP.Address)
	if err != nil {
		return fmt.Errorf("%w: Android HTTP address must use host:port form", ErrInvalid)
	}
	address, err := netip.ParseAddr(host)
	if err != nil {
		return fmt.Errorf("%w: Android HTTP address must use an IP literal", ErrInvalid)
	}
	if address.IsLoopback() {
		return nil
	}
	lanValue, _ := lookup("TELDRIVE_ANDROID_LAN_SHARING")
	if lanValue == "1" && address.IsUnspecified() {
		return nil
	}
	return fmt.Errorf("%w: Android HTTP must bind to loopback unless LAN sharing is explicitly enabled", ErrInvalid)
}

func requirePathWithin(name, root, path string, allowEmpty bool) error {
	path = strings.TrimSpace(path)
	if path == "" && allowEmpty {
		return nil
	}
	if !filepath.IsAbs(path) {
		return fmt.Errorf("%w: Android %s must be an absolute app-private path", ErrInvalid, name)
	}
	root = filepath.Clean(root)
	path = filepath.Clean(path)
	relative, err := filepath.Rel(root, path)
	if err != nil || relative == ".." || strings.HasPrefix(relative, ".."+string(filepath.Separator)) {
		return fmt.Errorf("%w: Android %s must stay inside its app-private directory", ErrInvalid, name)
	}
	return nil
}
