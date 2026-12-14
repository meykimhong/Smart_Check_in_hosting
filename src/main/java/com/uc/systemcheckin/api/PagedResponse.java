package com.uc.systemcheckin.api;

import java.util.List;

public record PagedResponse<T>(long total, int page, int size, int pages, List<T> data) {
}
