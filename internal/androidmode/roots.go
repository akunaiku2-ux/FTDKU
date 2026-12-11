package androidmode

import (
	"crypto/x509"
	"encoding/pem"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"sync"
)

var rootsOnce sync.Once
var rootsInitErr error

// ConfigureRootCAs augments Go's system roots with Android's platform trust
// store. It runs only in the explicit embedded mode and never disables TLS checks.
func ConfigureRootCAs(lookup func(string) (string, bool)) error {
	if !Enabled(lookup) {
		return nil
	}
	rootsOnce.Do(func() {
		pool, err := x509.SystemCertPool()
		if err != nil || pool == nil {
			pool = x509.NewCertPool()
		}
		if err := appendCertDirectory(pool, "/system/etc/security/cacerts"); err != nil && len(pool.Subjects()) == 0 {
			rootsInitErr = fmt.Errorf("load Android system CA certificates: %w", err)
			return
		}
		if len(pool.Subjects()) == 0 {
			rootsInitErr = errors.New("Android system CA trust store contains no certificates")
			return
		}
		x509.SetFallbackRoots(pool)
	})
	return rootsInitErr
}

func appendCertDirectory(pool *x509.CertPool, directory string) error {
	entries, err := os.ReadDir(directory)
	if err != nil {
		return err
	}
	var loaded int
	for _, entry := range entries {
		if entry.IsDir() {
			continue
		}
		content, err := os.ReadFile(filepath.Join(directory, entry.Name()))
		if err != nil {
			continue
		}
		if pool.AppendCertsFromPEM(content) {
			loaded++
			continue
		}
		block, _ := pem.Decode(content)
		if block == nil {
			block = &pem.Block{Type: "CERTIFICATE", Bytes: content}
		}
		cert, err := x509.ParseCertificate(block.Bytes)
		if err == nil {
			pool.AddCert(cert)
			loaded++
		}
	}
	if loaded == 0 {
		return fmt.Errorf("no readable CA certificates in %s", directory)
	}
	return nil
}
