const FINANCIAL_DATA_UPDATED_EVENT = "payflow:financial-data-updated";

export function notifyFinancialDataUpdated() {
  window.dispatchEvent(new Event(FINANCIAL_DATA_UPDATED_EVENT));
}

export { FINANCIAL_DATA_UPDATED_EVENT };
