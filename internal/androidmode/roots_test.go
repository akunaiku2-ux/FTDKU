package androidmode

import (
	"crypto/ecdsa"
	"crypto/elliptic"
	"crypto/rand"
	"crypto/x509"
	"crypto/x509/pkix"
	"encoding/pem"
	"math/big"
	"os"
	"path/filepath"
	"testing"
	"time"
)

func TestAppendCertDirectoryAddsPlatformStylePEMCertificate(t *testing.T) {
	key, err := ecdsa.GenerateKey(elliptic.P256(), rand.Reader)
	if err != nil {
		t.Fatal(err)
	}
	now := time.Now()
	template := &x509.Certificate{
		SerialNumber: big.NewInt(1),
		Subject:      pkix.Name{CommonName: "test root"},
		NotBefore:    now.Add(-time.Hour),
		NotAfter:     now.Add(time.Hour),
		IsCA:         true,
		BasicConstraintsValid: true,
		KeyUsage: x509.KeyUsageCertSign | x509.KeyUsageCRLSign,
	}
	der, err := x509.CreateCertificate(rand.Reader, template, template, &key.PublicKey, key)
	if err != nil {
		t.Fatal(err)
	}
	directory := t.TempDir()
	path := filepath.Join(directory, "test-root.0")
	if err := os.WriteFile(path, pem.EncodeToMemory(&pem.Block{Type: "CERTIFICATE", Bytes: der}), 0o600); err != nil {
		t.Fatal(err)
	}
	pool := x509.NewCertPool()
	if err := appendCertDirectory(pool, directory); err != nil {
		t.Fatal(err)
	}
	if len(pool.Subjects()) != 1 {
		t.Fatalf("loaded CA subjects = %d, want 1", len(pool.Subjects()))
	}
}

func TestAppendCertDirectoryRejectsEmptyDirectory(t *testing.T) {
	if err := appendCertDirectory(x509.NewCertPool(), t.TempDir()); err == nil {
		t.Fatal("empty CA directory unexpectedly succeeded")
	}
}
