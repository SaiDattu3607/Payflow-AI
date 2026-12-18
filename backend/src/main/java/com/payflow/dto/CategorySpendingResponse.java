package com.payflow.dto;

import java.time.YearMonth;
import java.util.List;

public record CategorySpendingResponse(YearMonth month, List<CategorySpendingItem> categories) {}
