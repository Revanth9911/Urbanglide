import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Car, KeyRound, Mail, Shield, User, AlertCircle, ArrowRight, Sparkles } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { ApiError } from '../api/client';
import type { UserRole } from '../types';

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();

  const [loginMode, setLoginMode] = useState<'ALL' | UserRole>('PASSENGER');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setFieldErrors({});
    setSubmitting(true);

    try {
      const expectedRole = loginMode === 'ALL' ? undefined : loginMode;
      await login(email.trim(), password, expectedRole);
      navigate('/dashboard');
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
        if (err.fieldErrors) setFieldErrors(err.fieldErrors);
      } else if (err instanceof Error) {
        setError(err.message);
      } else {
        setError('Unable to sign in');
      }
    } finally {
      setSubmitting(false);
    }
  }

  const isCaptainMode = loginMode === 'DRIVER';

  return (
    <div className="min-h-screen bg-slate-950 flex flex-col lg:flex-row">
      {/* Brand Hero Panel with Custom Artwork */}
      <div className="lg:w-1/2 relative overflow-hidden p-8 sm:p-12 lg:p-14 flex flex-col justify-between text-white">
        <img
          src={isCaptainMode ? '/images/captain-banner.jpg' : '/images/hero-mobility.jpg'}
          alt="UrbanGlide Mobility"
          className="absolute inset-0 w-full h-full object-cover opacity-40 transition-all duration-500"
        />
        <div className="absolute inset-0 bg-gradient-to-t from-slate-950 via-slate-950/80 to-slate-950/60" />

        <div className="relative z-10">
          <div className="inline-flex items-center gap-3">
            <div
              className={`h-11 w-11 rounded-xl flex items-center justify-center font-bold shadow-lg ${
                isCaptainMode ? 'bg-amber-400 text-slate-950' : 'bg-emerald-500 text-slate-950'
              }`}
            >
              <Car className="h-6 w-6" />
            </div>
            <div>
              <h1 className="text-xl font-bold tracking-tight">UrbanGlide</h1>
              <p className={`text-xs font-semibold ${isCaptainMode ? 'text-amber-400' : 'text-emerald-400'}`}>
                {isCaptainMode ? 'Captain / Driver Portal' : 'Smart Ride-Sharing & Carpool'}
              </p>
            </div>
          </div>

          <div className="mt-10 max-w-lg">
            <span
              className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold mb-4 ${
                isCaptainMode
                  ? 'bg-amber-400/20 text-amber-300 border border-amber-400/30'
                  : 'bg-emerald-500/20 text-emerald-300 border border-emerald-500/30'
              }`}
            >
              <Sparkles className="h-3.5 w-3.5" />
              {isCaptainMode ? 'Rapido-Style Captain Dispatch' : 'Bike · Auto · Cab · Carpool'}
            </span>
            <h2 className="text-3xl sm:text-4xl font-bold tracking-tight leading-tight">
              {isCaptainMode
                ? 'Go On Duty, Accept Nearby Rides & Track Every Passenger Booking.'
                : 'Book Bike, Auto, Cab & Intercity Carpools in Seconds.'}
            </h2>
            <p className="mt-4 text-slate-300 text-sm sm:text-base leading-relaxed">
              Backed by Eureka service discovery, JWT security, atomic seat locking, and real-time MySQL synchronization.
            </p>
          </div>
        </div>

        {/* Vehicle Preview Strip */}
        <div className="relative z-10 mt-10 grid grid-cols-3 gap-3 pt-6 border-t border-white/15">
          {[
            { label: 'Quick Bike', price: '₹8/km', img: '/images/tier-bike.jpg' },
            { label: 'City Auto', price: '₹13/km', img: '/images/tier-auto.jpg' },
            { label: 'Prime Cab', price: '₹18/km', img: '/images/tier-cab.jpg' },
          ].map((v) => (
            <div key={v.label} className="rounded-xl bg-white/10 backdrop-blur-md border border-white/15 p-2.5 flex items-center gap-2.5">
              <img src={v.img} alt={v.label} className="h-10 w-10 rounded-lg object-cover bg-slate-100 shrink-0" />
              <div className="min-w-0">
                <p className="text-xs font-bold text-white truncate">{v.label}</p>
                <p className="text-[11px] text-amber-300 font-semibold">{v.price}</p>
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Form Panel */}
      <div className="lg:w-1/2 bg-slate-50 flex items-center justify-center p-6 sm:p-12">
        <div className="w-full max-w-md bg-white rounded-2xl shadow-xl shadow-slate-200/70 border border-slate-200 p-8">
          <h3 className="text-2xl font-bold text-slate-900">Sign in to UrbanGlide</h3>
          <p className="text-sm text-slate-500 mt-1">Select User Login or Rider / Driver Login below.</p>

          {/* User Login vs Rider/Driver Login Tabs */}
          <div className="mt-6 grid grid-cols-3 gap-1.5 p-1 bg-slate-100 rounded-xl">
            <button
              type="button"
              onClick={() => setLoginMode('PASSENGER')}
              className={`flex items-center justify-center gap-1.5 py-2.5 px-2 rounded-lg text-xs font-semibold transition-all cursor-pointer ${
                loginMode === 'PASSENGER'
                  ? 'bg-emerald-600 text-white shadow-sm'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              <User className="h-3.5 w-3.5" />
              User Login
            </button>
            <button
              type="button"
              onClick={() => setLoginMode('DRIVER')}
              className={`flex items-center justify-center gap-1.5 py-2.5 px-2 rounded-lg text-xs font-semibold transition-all cursor-pointer ${
                loginMode === 'DRIVER'
                  ? 'bg-amber-400 text-slate-950 shadow-sm'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              <Car className="h-3.5 w-3.5" />
              Rider / Driver
            </button>
            <button
              type="button"
              onClick={() => setLoginMode('ALL')}
              className={`flex items-center justify-center gap-1.5 py-2.5 px-2 rounded-lg text-xs font-semibold transition-all cursor-pointer ${
                loginMode === 'ALL'
                  ? 'bg-slate-900 text-white shadow-sm'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              <Shield className="h-3.5 w-3.5" />
              Auto Role
            </button>
          </div>

          {error && (
            <div className="mt-5 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-sm flex items-start gap-2.5">
              <AlertCircle className="h-4.5 w-4.5 shrink-0 mt-0.5" />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} className="mt-6 space-y-4">
            <div>
              <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600 mb-1.5">
                Email Address
              </label>
              <div className="relative">
                <Mail className="h-4.5 w-4.5 text-slate-400 absolute left-3.5 top-3" />
                <input
                  type="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="you@example.com"
                  className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500 focus:border-emerald-500"
                />
              </div>
              {fieldErrors.email && <p className="text-xs text-rose-600 mt-1">{fieldErrors.email}</p>}
            </div>

            <div>
              <label className="block text-xs font-semibold uppercase tracking-wide text-slate-600 mb-1.5">
                Password
              </label>
              <div className="relative">
                <KeyRound className="h-4.5 w-4.5 text-slate-400 absolute left-3.5 top-3" />
                <input
                  type="password"
                  required
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Enter your password"
                  className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-emerald-500 focus:border-emerald-500"
                />
              </div>
              {fieldErrors.password && <p className="text-xs text-rose-600 mt-1">{fieldErrors.password}</p>}
            </div>

            <button
              type="submit"
              disabled={submitting}
              className={`w-full py-3 px-4 rounded-xl font-bold text-sm flex items-center justify-center gap-2 transition-colors shadow-lg cursor-pointer ${
                isCaptainMode
                  ? 'bg-amber-400 hover:bg-amber-300 text-slate-950 shadow-amber-400/20'
                  : 'bg-emerald-600 hover:bg-emerald-700 text-white shadow-emerald-600/20'
              }`}
            >
              {submitting
                ? 'Signing in...'
                : `Sign In${loginMode === 'ALL' ? '' : ` as ${isCaptainMode ? 'Captain / Driver' : 'User (Passenger)'}`}`}
              <ArrowRight className="h-4 w-4" />
            </button>
          </form>

          <p className="mt-6 text-center text-sm text-slate-600">
            New to UrbanGlide?{' '}
            <Link to="/register" className="font-semibold text-emerald-600 hover:text-emerald-700">
              Create an account
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
