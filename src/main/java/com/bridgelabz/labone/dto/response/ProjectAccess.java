package com.bridgelabz.labone.dto.response;

/**
 * A project the caller can see, for modules that work inside a project.
 *
 * @param leadOrMember true when the caller leads the project or is a member of it
 */
public record ProjectAccess(String id, String name, boolean leadOrMember) {
}
