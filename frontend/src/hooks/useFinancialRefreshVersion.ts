import { useEffect, useState } from "react";
import { FINANCIAL_DATA_UPDATED_EVENT } from "../utils/financialRefresh";

export function useFinancialRefreshVersion() {
  const [version, setVersion] = useState(0);

  useEffect(() => {
    const handleUpdate = () => setVersion((current) => current + 1);
    window.addEventListener(FINANCIAL_DATA_UPDATED_EVENT, handleUpdate);

    return () => {
      window.removeEventListener(FINANCIAL_DATA_UPDATED_EVENT, handleUpdate);
    };
  }, []);

  return version;
}
