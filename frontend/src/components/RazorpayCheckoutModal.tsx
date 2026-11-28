import { useEffect, useRef, useState } from 'react';
import { AlertCircle, CheckCircle2, CreditCard, Lock, ShieldCheck, Smartphone, Wallet, X } from 'lucide-react';
import { paymentApi } from '../api/client';
import type { PaymentOrderResponse, PaymentTransaction } from '../types';

declare global {
  interface Window {
    Razorpay?: new (options: Record<string, any>) => {
      open: () => void;
    };
  }
}

interface Props {
  order: PaymentOrderResponse;
  token: string;
  passengerName: string;
  passengerEmail: string;
  passengerPhone?: string | null;
  routeSummary: string;
  onSuccess: (verifiedTx: PaymentTransaction) => void;
  onCancel: () => void;
}

export function RazorpayCheckoutModal({
  order,
  token,
  passengerName,
  passengerEmail,
  passengerPhone,
  routeSummary,
  onSuccess,
  onCancel,
}: Props) {
  const [method, setMethod] = useState<'UPI' | 'CARD' | 'WALLET'>(
    order.transaction.paymentMethod === 'CARD'
      ? 'CARD'
      : order.transaction.paymentMethod === 'WALLET'
      ? 'WALLET'
      : 'UPI'
  );
  const [upiId, setUpiId] = useState('urbanglide@okicici');
  const [processing, setProcessing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const autoOpenedRef = useRef(false);

  useEffect(() => {
    if (order.razorpayCheckoutEnabled && !autoOpenedRef.current) {
      autoOpenedRef.current = true;
      handleOpenLiveRazorpay();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [order.razorpayCheckoutEnabled]);

  async function handleOpenLiveRazorpay() {
    if (!window.Razorpay) {
      setError('Razorpay Checkout script failed to load. Check internet connection.');
      return;
    }
    setProcessing(true);
    setError(null);
    const rz = new window.Razorpay({
      key: order.razorpayKeyId,
      amount: order.amountInPaise,
      currency: order.currency,
      name: 'UrbanGlide Mobility',
      description: routeSummary,
      order_id: order.transaction.razorpayOrderId,
      prefill: {
        name: passengerName,
        email: passengerEmail,
        contact: passengerPhone || '',
      },
      theme: { color: '#0f172a' },
      modal: {
        ondismiss: () => setProcessing(false),
      },
      handler: async (response: {
        razorpay_order_id: string;
        razorpay_payment_id: string;
        razorpay_signature: string;
      }) => {
        try {
          const verified = await paymentApi.verifyPayment(token, {
            razorpayOrderId: response.razorpay_order_id,
            razorpayPaymentId: response.razorpay_payment_id,
            razorpaySignature: response.razorpay_signature,
            paymentMethod: method,
          });
          onSuccess(verified);
        } catch (err) {
          setError(err instanceof Error ? err.message : 'Razorpay verification failed');
          setProcessing(false);
        }
      },
    });
    rz.open();
  }

  async function handleSandboxPay() {
    setProcessing(true);
    setError(null);
    try {
      const verified = await paymentApi.completeSandbox(token, order.transaction.id, method);
      onSuccess(verified);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Payment failed');
    } finally {
      setProcessing(false);
    }
  }

  return (
    <div className="fixed inset-0 bg-slate-950/75 backdrop-blur-sm flex items-center justify-center p-4 z-50">
      <div className="bg-white rounded-3xl max-w-md w-full overflow-hidden shadow-2xl border border-slate-200">
        {/* Razorpay-style Header */}
        <div className="bg-slate-950 text-white p-5 flex items-center justify-between">
          <div>
            <div className="flex items-center gap-2">
              <span className="px-2 py-0.5 rounded bg-amber-400 text-slate-950 text-[10px] font-extrabold uppercase">
                {order.razorpayCheckoutEnabled ? 'Razorpay Live Test' : 'Razorpay Sandbox Mode'}
              </span>
              <span className="text-[11px] font-mono text-slate-400">
                {order.transaction.razorpayOrderId}
              </span>
            </div>
            <h3 className="text-lg font-extrabold mt-1">UrbanGlide Checkout</h3>
            <p className="text-xs text-slate-300 truncate max-w-[280px]">{routeSummary}</p>
          </div>
          <button
            type="button"
            onClick={onCancel}
            className="p-1.5 rounded-lg hover:bg-white/10 text-slate-300 cursor-pointer"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <div className="p-6 space-y-5">
          <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200 flex items-center justify-between">
            <div>
              <p className="text-xs text-slate-500">Payable Fare</p>
              <p className="text-2xl font-extrabold text-slate-900">₹{order.transaction.amount}</p>
            </div>
            <div className="text-right text-xs text-slate-500">
              <p className="font-semibold text-slate-800">{passengerName}</p>
              <p>Receipt: {order.transaction.receiptNumber}</p>
            </div>
          </div>

          {!order.razorpayCheckoutEnabled && (
            <div className="p-3 rounded-xl bg-amber-50 border border-amber-200 text-[11px] text-amber-900 flex items-start gap-2">
              <ShieldCheck className="h-4 w-4 text-amber-600 shrink-0 mt-0.5" />
              <span>
                Running in <strong>HMAC-SHA256 Sandbox</strong> (set{' '}
                <code>RAZORPAY_KEY_ID</code> &amp; <code>RAZORPAY_KEY_SECRET</code> env vars to open live{' '}
                <code>checkout.razorpay.com</code>).
              </span>
            </div>
          )}

          <div>
            <label className="block text-xs font-bold uppercase text-slate-500 mb-2">
              Choose Payment Method
            </label>
            <div className="grid grid-cols-3 gap-2">
              {[
                { id: 'UPI' as const, label: 'UPI / QR', icon: Smartphone },
                { id: 'CARD' as const, label: 'Card', icon: CreditCard },
                { id: 'WALLET' as const, label: 'Wallet', icon: Wallet },
              ].map((item) => {
                const Icon = item.icon;
                const active = method === item.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => setMethod(item.id)}
                    className={`p-3 rounded-xl border-2 text-xs font-bold flex flex-col items-center gap-1.5 cursor-pointer ${
                      active
                        ? 'border-emerald-600 bg-emerald-50 text-emerald-800'
                        : 'border-slate-200 text-slate-600 hover:border-slate-300'
                    }`}
                  >
                    <Icon className="h-4 w-4" />
                    {item.label}
                  </button>
                );
              })}
            </div>
          </div>

          {!order.razorpayCheckoutEnabled && method === 'UPI' && (
            <div>
              <label className="block text-xs font-semibold text-slate-600 mb-1">Test UPI VPA</label>
              <input
                type="text"
                value={upiId}
                onChange={(e) => setUpiId(e.target.value)}
                className="w-full px-3.5 py-2 rounded-xl border border-slate-300 text-sm font-mono"
              />
            </div>
          )}

          {error && (
            <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-xs font-semibold flex items-center gap-2">
              <AlertCircle className="h-4 w-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          <div className="flex items-center justify-center gap-1.5 text-[11px] text-slate-500">
            <Lock className="h-3.5 w-3.5 text-emerald-600" />
            Secured by HMAC-SHA256 verification · Auto-refunds on cancel/reject
          </div>

          <div className="flex gap-2.5">
            <button
              type="button"
              onClick={onCancel}
              className="flex-1 py-3 rounded-xl border border-slate-300 text-xs font-bold text-slate-700 cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="button"
              disabled={processing}
              onClick={order.razorpayCheckoutEnabled ? handleOpenLiveRazorpay : handleSandboxPay}
              className="flex-1 py-3 rounded-xl bg-emerald-600 hover:bg-emerald-700 disabled:opacity-60 text-white text-xs font-extrabold flex items-center justify-center gap-1.5 cursor-pointer shadow-lg shadow-emerald-600/20"
            >
              <CheckCircle2 className="h-4 w-4" />
              {processing
                ? 'Verifying...'
                : order.razorpayCheckoutEnabled
                ? `Pay ₹${order.transaction.amount} via Razorpay`
                : `Pay ₹${order.transaction.amount} (${method})`}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
