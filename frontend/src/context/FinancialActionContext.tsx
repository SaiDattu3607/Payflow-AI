import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import {
  FinancialActionDialog,
  type FinancialAction,
} from "../components/dashboard/FinancialActionDialog";

interface FinancialActionContextValue {
  openAction: (action: FinancialAction) => void;
}

const FinancialActionContext =
  createContext<FinancialActionContextValue | null>(null);

export function FinancialActionProvider({
  children,
}: {
  children: ReactNode;
}) {
  const [action, setAction] = useState<FinancialAction | null>(null);
  const openAction = useCallback((nextAction: FinancialAction) => {
    setAction(nextAction);
  }, []);
  const closeAction = useCallback(() => setAction(null), []);
  const value = useMemo(() => ({ openAction }), [openAction]);

  return (
    <FinancialActionContext.Provider value={value}>
      {children}
      <FinancialActionDialog
        action={action ?? "deposit"}
        open={action !== null}
        onClose={closeAction}
      />
    </FinancialActionContext.Provider>
  );
}

export function useFinancialActions() {
  const context = useContext(FinancialActionContext);

  if (!context) {
    throw new Error(
      "useFinancialActions must be used within a FinancialActionProvider.",
    );
  }

  return context;
}
