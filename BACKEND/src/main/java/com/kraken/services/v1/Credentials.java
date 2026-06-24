package com.kraken.services.v1;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties({"secret", "email"})
public record Credentials(String secret, String email) {

	@Override
	public String toString() {
		return "Credentials(secret=REDACTED, email=REDACTED)";
	}
}