import React, { useEffect, useState } from 'react';
import { AlertCircle, Camera, CheckCircle2, Key, RefreshCw, Save, ShieldCheck } from 'lucide-react';
import { ApiError, authApi, decodeJwt, getProfileImageUrl, userApi } from '../api/client';
import { useAuth } from '../context/AuthContext';

export function ProfilePage() {
  const { profile, token, setProfile, refreshProfile } = useAuth();

  const [name, setName] = useState(profile?.name || '');
  const [phone, setPhone] = useState(profile?.phone || '');
  const [gender, setGender] = useState(profile?.gender || 'Male');
  const [city, setCity] = useState(profile?.city || '');
  const [vehicleModel, setVehicleModel] = useState(profile?.vehicleModel || '');
  const [vehicleNumber, setVehicleNumber] = useState(profile?.vehicleNumber || '');
  const [bio, setBio] = useState(profile?.bio || '');
  const [imageFile, setImageFile] = useState<File | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);

  const [saving, setSaving] = useState(false);
  const [authMeResult, setAuthMeResult] = useState<string | null>(null);
  const [toast, setToast] = useState<{ type: 'success' | 'error'; text: string } | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (profile) {
      setName(profile.name || '');
      setPhone(profile.phone || '');
      setGender(profile.gender || 'Male');
      setCity(profile.city || '');
      setVehicleModel(profile.vehicleModel || '');
      setVehicleNumber(profile.vehicleNumber || '');
      setBio(profile.bio || '');
    }
  }, [profile]);

  const decoded = token ? decodeJwt(token) : null;
  const activeAvatar = previewUrl || getProfileImageUrl(profile?.profileImage);

  function handleFileChange(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0] || null;
    setImageFile(file);
    if (file) {
      setPreviewUrl(URL.createObjectURL(file));
    }
  }

  async function handleSave(e: React.FormEvent) {
    e.preventDefault();
    if (!token) return;
    setSaving(true);
    setToast(null);
    setFieldErrors({});
    try {
      const updated = await userApi.updateProfile(
        token,
        {
          name: name.trim(),
          phone: phone.trim(),
          gender,
          city: city.trim(),
          vehicleModel: vehicleModel.trim(),
          vehicleNumber: vehicleNumber.trim(),
          bio: bio.trim(),
        },
        imageFile
      );
      setProfile(updated);
      localStorage.setItem('urbanglide_user_profile', JSON.stringify(updated));
      setImageFile(null);
      setPreviewUrl(null);
      setToast({ type: 'success', text: 'Profile and details saved to MySQL database!' });
    } catch (err) {
      if (err instanceof ApiError) {
        setToast({ type: 'error', text: err.message });
        if (err.fieldErrors) setFieldErrors(err.fieldErrors);
      } else {
        setToast({ type: 'error', text: 'Failed to update profile' });
      }
    } finally {
      setSaving(false);
    }
  }

  async function verifyJwtWithAuthService() {
    if (!token) return;
    try {
      const res = await authApi.me(token);
      setAuthMeResult(res);
      await refreshProfile();
    } catch (err) {
      setAuthMeResult(err instanceof Error ? err.message : 'Verification failed');
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Profile &amp; Account Sync</h1>
        <p className="text-sm text-slate-500 mt-0.5">
          Manage your personal details, photo, vehicle info, and verify live JWT token synchronization.
        </p>
      </div>

      {toast && (
        <div
          className={`p-4 rounded-xl border text-sm flex items-center gap-2.5 ${
            toast.type === 'success'
              ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
              : 'bg-rose-50 border-rose-200 text-rose-800'
          }`}
        >
          {toast.type === 'success' ? <CheckCircle2 className="h-4 w-4" /> : <AlertCircle className="h-4 w-4" />}
          <span>{toast.text}</span>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Editable Profile Form */}
        <form onSubmit={handleSave} className="lg:col-span-2 bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-6">
          <div className="flex flex-col sm:flex-row sm:items-center gap-5 pb-6 border-b border-slate-100">
            <div className="relative">
              {activeAvatar ? (
                <img
                  src={activeAvatar}
                  alt={profile?.name || 'Avatar'}
                  className="h-20 w-20 rounded-full object-cover border-2 border-emerald-500"
                />
              ) : (
                <div className="h-20 w-20 rounded-full bg-emerald-100 text-emerald-800 flex items-center justify-center text-2xl font-bold">
                  {profile?.name?.charAt(0).toUpperCase() || 'U'}
                </div>
              )}
              <label
                htmlFor="avatarUpload"
                className="absolute bottom-0 right-0 h-7 w-7 rounded-full bg-slate-900 text-white flex items-center justify-center cursor-pointer hover:bg-emerald-600 transition-colors"
                title="Upload profile photo"
              >
                <Camera className="h-3.5 w-3.5" />
                <input id="avatarUpload" type="file" accept="image/*" onChange={handleFileChange} className="hidden" />
              </label>
            </div>
            <div>
              <h2 className="text-xl font-bold text-slate-900">{profile?.name}</h2>
              <p className="text-sm text-slate-500">{profile?.email}</p>
              <div className="flex items-center gap-2 mt-1.5">
                <span className="px-2.5 py-0.5 rounded-full bg-emerald-100 text-emerald-700 text-xs font-semibold">
                  {profile?.role}
                </span>
                <span className="text-xs text-slate-600">Rating ★ {profile?.rating?.toFixed(1) ?? '5.0'}</span>
              </div>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="block text-xs font-semibold text-slate-600 mb-1">Full Name *</label>
              <input
                type="text"
                required
                value={name}
                onChange={(e) => setName(e.target.value)}
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
              />
              {fieldErrors.name && <p className="text-xs text-rose-600 mt-1">{fieldErrors.name}</p>}
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-600 mb-1">Email (Synced from Auth)</label>
              <input
                type="email"
                disabled
                value={profile?.email || ''}
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 bg-slate-100 text-slate-500 text-sm"
              />
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-600 mb-1">Phone Number</label>
              <input
                type="tel"
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                placeholder="+919876543210"
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
              />
              {fieldErrors.phone && <p className="text-xs text-rose-600 mt-1">{fieldErrors.phone}</p>}
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-600 mb-1">Gender</label>
              <select
                value={gender}
                onChange={(e) => setGender(e.target.value)}
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm bg-white"
              >
                <option value="Male">Male</option>
                <option value="Female">Female</option>
                <option value="Non-binary">Non-binary</option>
                <option value="Prefer not to say">Prefer not to say</option>
              </select>
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-600 mb-1">City</label>
              <input
                type="text"
                value={city}
                onChange={(e) => setCity(e.target.value)}
                placeholder="Hyderabad"
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
              />
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-600 mb-1">Vehicle Model (Drivers)</label>
              <input
                type="text"
                value={vehicleModel}
                onChange={(e) => setVehicleModel(e.target.value)}
                placeholder="Hyundai Creta"
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
              />
            </div>

            <div>
              <label className="block text-xs font-semibold text-slate-600 mb-1">Vehicle Plate Number</label>
              <input
                type="text"
                value={vehicleNumber}
                onChange={(e) => setVehicleNumber(e.target.value)}
                placeholder="TS09AB1234"
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
              />
            </div>

            <div className="sm:col-span-2">
              <label className="block text-xs font-semibold text-slate-600 mb-1">Bio / Commute Preferences</label>
              <textarea
                rows={3}
                value={bio}
                onChange={(e) => setBio(e.target.value)}
                placeholder="Music friendly, AC car, punctual morning commutes..."
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-300 text-sm"
              />
            </div>
          </div>

          <button
            type="submit"
            disabled={saving}
            className="px-6 py-2.5 rounded-xl bg-emerald-600 hover:bg-emerald-700 disabled:opacity-60 text-white text-sm font-semibold flex items-center gap-2 cursor-pointer"
          >
            <Save className="h-4 w-4" />
            {saving ? 'Saving to MySQL...' : 'Save Profile Changes'}
          </button>
        </form>

        {/* Token & Database Sync Card */}
        <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4 h-fit">
          <div className="flex items-center gap-2 text-slate-900 font-bold">
            <Key className="h-4.5 w-4.5 text-emerald-600" />
            JWT &amp; Database Sync
          </div>
          <div className="space-y-2 text-xs">
            <div className="flex justify-between py-1.5 border-b border-slate-100">
              <span className="text-slate-500">Auth User ID</span>
              <span className="font-mono font-semibold">#{profile?.authUserId}</span>
            </div>
            <div className="flex justify-between py-1.5 border-b border-slate-100">
              <span className="text-slate-500">User Profile ID</span>
              <span className="font-mono font-semibold">#{profile?.id}</span>
            </div>
            <div className="flex justify-between py-1.5 border-b border-slate-100">
              <span className="text-slate-500">JWT Subject</span>
              <span className="font-mono truncate max-w-[160px]">{decoded?.sub || '—'}</span>
            </div>
            <div className="flex justify-between py-1.5 border-b border-slate-100">
              <span className="text-slate-500">JWT Role Claim</span>
              <span className="font-mono font-semibold">{decoded?.role || '—'}</span>
            </div>
            <div className="flex justify-between py-1.5 border-b border-slate-100">
              <span className="text-slate-500">Token Expires</span>
              <span className="font-mono">
                {decoded?.exp ? new Date(decoded.exp * 1000).toLocaleDateString() : '—'}
              </span>
            </div>
          </div>

          <div>
            <p className="text-xs font-semibold text-slate-600 mb-1">Active Bearer Token</p>
            <div className="p-2.5 rounded-lg bg-slate-900 text-emerald-400 font-mono text-[10px] break-all max-h-24 overflow-y-auto">
              {token}
            </div>
          </div>

          <button
            type="button"
            onClick={verifyJwtWithAuthService}
            className="w-full py-2.5 px-3 rounded-xl border border-slate-300 hover:bg-slate-50 text-xs font-semibold text-slate-800 flex items-center justify-center gap-2 cursor-pointer"
          >
            <RefreshCw className="h-3.5 w-3.5 text-emerald-600" />
            Verify Token via /api/auth/me
          </button>

          {authMeResult && (
            <div className="p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-xs text-emerald-800 flex items-center gap-2">
              <ShieldCheck className="h-4 w-4 shrink-0" />
              <span>{authMeResult}</span>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
