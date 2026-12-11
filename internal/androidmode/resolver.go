// Package androidmode contains opt-in runtime adaptations for the embedded
// Android server. The normal CLI/server path is unchanged unless explicitly enabled.
package androidmode

import (
	"context"
	"errors"
	"fmt"
	"net"
	"net/netip"
	"strconv"
	"strings"
	"time"
)

const (
	ModeEnv       = "TELDRIVE_ANDROID_MODE"
	DNSServersEnv = "TELDRIVE_DNS_SERVERS"
)

var fallbackDNSServers = []string{"1.1.1.1:53", "8.8.8.8:53", "9.9.9.9:53"}

// Enabled reports whether the embedded Android runtime was explicitly enabled.
func Enabled(lookup func(string) (string, bool)) bool {
	if lookup == nil {
		return false
	}
	value, ok := lookup(ModeEnv)
	return ok && strings.TrimSpace(value) == "1"
}

// ParseDNSServers accepts comma-separated IPv4/IPv6 addresses or IP:port pairs.
// Host names are intentionally rejected: DNS bootstrap must not depend on DNS.
func ParseDNSServers(value string) ([]string, error) {
	var servers []string
	seen := make(map[string]struct{})
	for _, raw := range strings.Split(value, ",") {
		token := strings.TrimSpace(raw)
		if token == "" {
			continue
		}
		address, err := parseDNSServer(token)
		if err != nil {
			return nil, fmt.Errorf("invalid DNS server %q: %w", token, err)
		}
		if _, exists := seen[address]; exists {
			continue
		}
		seen[address] = struct{}{}
		servers = append(servers, address)
	}
	return servers, nil
}

func parseDNSServer(token string) (string, error) {
	if address, err := netip.ParseAddr(token); err == nil {
		return net.JoinHostPort(address.String(), "53"), nil
	}
	host, port, err := net.SplitHostPort(token)
	if err != nil {
		return "", errors.New("expected an IP address or IP:port")
	}
	if _, err := netip.ParseAddr(host); err != nil {
		return "", errors.New("DNS host must be an IP address")
	}
	portNumber, err := strconv.Atoi(port)
	if err != nil || portNumber < 1 || portNumber > 65535 {
		return "", errors.New("DNS port must be between 1 and 65535")
	}
	return net.JoinHostPort(host, port), nil
}

// NewResolver uses Android-provided resolvers first, followed by public fallback
// resolvers. net.Resolver requests TCP again when UDP responses are truncated.
func NewResolver(configured []string, dialer *net.Dialer) *net.Resolver {
	if dialer == nil {
		dialer = &net.Dialer{Timeout: 3 * time.Second, KeepAlive: 30 * time.Second}
	}
	servers := uniqueServers(append(append([]string(nil), configured...), fallbackDNSServers...))
	return &net.Resolver{
		PreferGo: true,
		Dial: func(ctx context.Context, network, _ string) (net.Conn, error) {
			var failures []error
			for _, server := range servers {
				conn, err := dialer.DialContext(ctx, network, server)
				if err == nil {
					return conn, nil
				}
				failures = append(failures, fmt.Errorf("%s: %w", server, err))
				if ctx.Err() != nil {
					break
				}
			}
			return nil, errors.Join(failures...)
		},
	}
}

func uniqueServers(servers []string) []string {
	result := make([]string, 0, len(servers))
	seen := make(map[string]struct{}, len(servers))
	for _, server := range servers {
		if _, exists := seen[server]; exists {
			continue
		}
		seen[server] = struct{}{}
		result = append(result, server)
	}
	return result
}

// ConfigureResolver only changes the process-global resolver in Android mode.
func ConfigureResolver(lookup func(string) (string, bool)) error {
	if !Enabled(lookup) {
		return nil
	}
	value, _ := lookup(DNSServersEnv)
	servers, err := ParseDNSServers(value)
	if err != nil {
		return err
	}
	net.DefaultResolver = NewResolver(servers, nil)
	return nil
}
