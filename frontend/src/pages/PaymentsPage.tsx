import { useCallback, useEffect, useState } from 'react';
import {
  AlertCircle,
  ArrowDownLeft,
  CheckCircle2,
  CreditCard,
  IndianRupee,
  RefreshCcw,
  RotateCcw,
  ShieldCheck,
  X,
} from 'lucide-react';
import { paymentApi } from '../api/client';
import { useAuth } from '../context/AuthContext';
import type { GatewayConfig, PaymentTransaction } from '../types';

export function PaymentsPage() {
  const { profile, token } = useAuth();
  const isDriver = profile?.role === 'DRIVER';

  const [config, setConfig] = useState<GatewayConfig | null>(null);
  const [transactions, setTransactions] = useState<PaymentTransaction[]>([]);
  const [loading, setLoading] = useState(true);
  const [toast, setToast] = useState<{ type: 'success' | 'error'; text: string } | null>(null);

  const loadPayments = useCallback(async () => {
    if (!token || !profile) return;
    setLoading(true);
    try {
      const [cfg, list] = await Promise.all([
        paymentApi.getConfig(token).catch(() => null),
        isDriver
          ? paymentApi.getDriverPayments(token, profile.authUserId)
          : paymentApi.getPassengerPayments(token, profile.id),
      ]);
      setConfig(cfg);
      setTransactions(list);
    } catch (err) {
      setToast({
        type: 'error',
        text: err instanceof Error ? err.message : 'Unable to reach Payment Service',
      });
    } finally {
      setLoading(false);
    }
  }, [token, profile, isDriver]);

  useEffect(() => {
    loadPayments();
  }, [loadPayments]);

  async function handleRefund(txId: number) {
    if (!token) return;
    setToast(null);
    try {
      const res = await paymentApi.refundTransaction(token, txId, 'Requested from Payments Ledger');
      setToast({
        type: 'success',
        text: `Transaction #${res.id} refunded (${res.refundId || res.status}).`,
      });
      loadPayments();
    } catch (err) {
      setToast({ type: 'error', text: err instanceof Error ? err.message : 'Refund failed' });
    }
  }

  const paidTotal = transactions
    .filter((t) => t.status === 'PAID')
    .reduce((sum, t) => sum + (t.amount || 0), 0);
  const refundedTotal = transactions
    .filter((t) => t.status === 'REFUNDED')
    .reduce((sum, t) => sum + (t.amount || 0), 0);
  const cashTotal = transactions
    .filter((t) => t.status === 'CASH_ON_RIDE')
    .reduce((sum, t) => sum + (t.amount || 0), 0);

  function statusBadge(status: string) {
    switch (status) {
      case 'PAID':
        return 'bg-emerald-100 text-emerald-700';
      case 'REFUNDED':
        return 'bg-indigo-100 text-indigo-700';
      case 'CASH_ON_RIDE':
        return 'bg-amber-100 text-amber-800';
      case 'CREATED':
        return 'bg-slate-100 text-slate-700';
      default:
        return 'bg-rose-100 text-rose-700';
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">
            {isDriver ? 'Captain Payouts & Settlements' : 'Payments, Receipts & Refunds'}
          </h1>
          <p className="text-sm text-slate-500 mt-0.5">
            Synced with MySQL (`ride_sharing_payments`) &amp; Razorpay Order/Refund Verification Service.
          </p>
        </div>
        <button
          onClick={loadPayments}
          className="px-4 py-2 rounded-xl border border-slate-300 bg-white hover:bg-slate-50 text-xs font-bold text-slate-700 flex items-center gap-1.5 cursor-pointer w-fit"
        >
          <RefreshCcw className="h-3.5 w-3.5" /> Refresh Ledger
        </button>
      </div>

      {toast && (
        <div
          className={`p-4 rounded-xl border text-sm flex items-center justify-between ${
            toast.type === 'success'
              ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
              : 'bg-rose-50 border-rose-200 text-rose-800'
          }`}
        >
          <div className="flex items-center gap-2">
            {toast.type === 'success' ? <CheckCircle2 className="h-4 w-4" /> : <AlertCircle className="h-4 w-4" />}
            <span>{toast.text}</span>
          </div>
          <button onClick={() => setToast(null)} className="cursor-pointer">
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* Gateway Status & KPIs */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-slate-950 text-white rounded-2xl p-5 border border-slate-800">
          <div className="flex items-center justify-between text-xs text-slate-400 font-semibold uppercase">
            <span>Gateway Mode</span>
            <ShieldCheck className="h-4 w-4 text-emerald-400" />
          </div>
          <p className="text-lg font-extrabold text-amber-400 mt-2">
            {config?.gatewayMode || 'Connecting...'}
          </p>
          <p className="text-[11px] text-slate-400 mt-1 truncate">
            Key: {config?.keyId || 'payment-service (8084)'}
          </p>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <div className="flex items-center justify-between text-xs text-slate-500 font-semibold uppercase">
            <span>{isDriver ? 'Online Settlements' : 'Total Paid Online'}</span>
            <IndianRupee className="h-4 w-4 text-emerald-600" />
          </div>
          <p className="text-2xl font-extrabold text-slate-900 mt-2">₹{paidTotal}</p>
          <p className="text-xs text-slate-500 mt-1">Verified via Razorpay HMAC-SHA256</p>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <div className="flex items-center justify-between text-xs text-slate-500 font-semibold uppercase">
            <span>Auto-Refunded</span>
            <ArrowDownLeft className="h-4 w-4 text-indigo-600" />
          </div>
          <p className="text-2xl font-extrabold text-slate-900 mt-2">₹{refundedTotal}</p>
          <p className="text-xs text-slate-500 mt-1">Returned on ride cancellation/reject</p>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <div className="flex items-center justify-between text-xs text-slate-500 font-semibold uppercase">
            <span>Cash on Ride</span>
            <CreditCard className="h-4 w-4 text-amber-500" />
          </div>
          <p className="text-2xl font-extrabold text-slate-900 mt-2">₹{cashTotal}</p>
          <p className="text-xs text-slate-500 mt-1">Direct cash trips recorded</p>
        </div>
      </div>

      {/* Ledger Table / Cards */}
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
        <h2 className="text-lg font-bold text-slate-900 mb-4">
          Transaction History ({transactions.length})
        </h2>

        {loading ? (
          <p className="text-sm text-slate-500 py-6">Loading payment ledger...</p>
        ) : transactions.length === 0 ? (
          <div className="text-center py-10 text-sm text-slate-500">
            No payment transactions recorded yet. Book a carpool or instant ride using UPI, Card, Wallet, or Cash!
          </div>
        ) : (
          <div className="space-y-3">
            {transactions.map((tx) => (
              <div
                key={tx.id}
                className="p-4 rounded-xl border border-slate-200 flex flex-col md:flex-row md:items-center justify-between gap-4"
              >
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-bold text-slate-900">
                      {tx.routeSummary || `${tx.referenceType} #${tx.referenceId ?? tx.id}`}
                    </span>
                    <span className={`px-2.5 py-0.5 rounded-full text-[11px] font-bold ${statusBadge(tx.status)}`}>
                      {tx.status}
                    </span>
                    <span className="px-2 py-0.5 rounded bg-slate-100 text-slate-700 text-[11px] font-semibold">
                      {tx.paymentMethod} · {tx.gatewayMode}
                    </span>
                  </div>
                  <p className="text-xs text-slate-500 font-mono">
                    {tx.receiptNumber}
                    {tx.razorpayOrderId ? ` · Order: ${tx.razorpayOrderId}` : ''}
                    {tx.razorpayPaymentId ? ` · PayID: ${tx.razorpayPaymentId}` : ''}
                    {tx.refundId ? ` · Refund: ${tx.refundId}` : ''}
                  </p>
                  {tx.passengerName && isDriver && (
                    <p className="text-xs text-slate-600">Passenger: {tx.passengerName}</p>
                  )}
                </div>

                <div className="flex items-center gap-3">
                  <span className="text-lg font-extrabold text-slate-900">₹{tx.amount}</span>
                  {!isDriver && tx.status === 'PAID' && (
                    <button
                      type="button"
                      onClick={() => handleRefund(tx.id)}
                      className="px-3 py-1.5 rounded-lg border border-indigo-200 hover:bg-indigo-50 text-indigo-700 text-xs font-bold flex items-center gap-1 cursor-pointer"
                    >
                      <RotateCcw className="h-3.5 w-3.5" /> Refund
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
