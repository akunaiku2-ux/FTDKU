package androidmode

import (
	"context"
	"net"
	"strings"
	"testing"
	"time"
)

func TestParseDNSServersIPv4IPv6AndDeduplication(t *testing.T) {
	got, err := ParseDNSServers(" 1.1.1.1, [2001:4860:4860::8888]:5353,1.1.1.1 ")
	if err != nil {
		t.Fatal(err)
	}
	want := []string{"1.1.1.1:53", "[2001:4860:4860::8888]:5353"}
	if strings.Join(got, ",") != strings.Join(want, ",") {
		t.Fatalf("ParseDNSServers() = %v, want %v", got, want)
	}
}

func TestParseDNSServersRejectsNamesAndInvalidPorts(t *testing.T) {
	for _, value := range []string{"dns.example.com", "1.1.1.1:0", "1.1.1.1:65536", "bad ip"} {
		if _, err := ParseDNSServers(value); err == nil {
			t.Errorf("ParseDNSServers(%q) unexpectedly succeeded", value)
		}
	}
}

func TestResolverFallsBackWhenFirstTCPResolverCannotBeReached(t *testing.T) {
	listener, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		t.Fatal(err)
	}
	defer listener.Close()
	accepted := make(chan net.Conn, 1)
	go func() {
		conn, acceptErr := listener.Accept()
		if acceptErr == nil {
			accepted <- conn
		}
	}()

	resolver := NewResolver([]string{"127.0.0.1:1", listener.Addr().String()}, &net.Dialer{Timeout: time.Second})
	ctx, cancel := context.WithTimeout(context.Background(), 2*time.Second)
	defer cancel()
	conn, err := resolver.Dial(ctx, "tcp", "ignored.invalid:53")
	if err != nil {
		t.Fatal(err)
	}
	defer conn.Close()
	select {
	case acceptedConn := <-accepted:
		defer acceptedConn.Close()
	case <-ctx.Done():
		t.Fatal("resolver did not attempt the next configured DNS server")
	}
}

func TestConfigureResolverIsOptIn(t *testing.T) {
	original := net.DefaultResolver
	if err := ConfigureResolver(func(string) (string, bool) { return "", false }); err != nil {
		t.Fatal(err)
	}
	if net.DefaultResolver != original {
		t.Fatal("default resolver changed while Android mode was disabled")
	}
}

func TestConfigureResolverUsesAndroidResolversAndFallbacks(t *testing.T) {
	original := net.DefaultResolver
	t.Cleanup(func() { net.DefaultResolver = original })
	lookup := func(key string) (string, bool) {
		switch key {
		case ModeEnv:
			return "1", true
		case DNSServersEnv:
			return "192.0.2.53", true
		default:
			return "", false
		}
	}
	if err := ConfigureResolver(lookup); err != nil {
		t.Fatal(err)
	}
	if net.DefaultResolver == original || net.DefaultResolver == nil || !net.DefaultResolver.PreferGo {
		t.Fatal("Android mode did not install the Go resolver")
	}
}
