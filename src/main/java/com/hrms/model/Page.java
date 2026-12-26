package com.hrms.model;

import java.util.List;

/**
 * Paginated query result carrying items for the current page and an accurate hasNext flag.
 */
public record Page<T>(List<T> items, boolean hasNext) {
}
