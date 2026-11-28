import { MapPin, Navigation, Radio } from 'lucide-react';
import type { DriverLocation } from '../types';

interface RouteMapPreviewProps {
  pickupLabel: string;
  dropLabel: string;
  pickupLat: number;
  pickupLon: number;
  destLat: number;
  destLon: number;
  nearbyDrivers: DriverLocation[];
  distanceKm: number;
}

export function RouteMapPreview({
  pickupLabel,
  dropLabel,
  pickupLat,
  pickupLon,
  destLat,
  destLon,
  nearbyDrivers,
  distanceKm,
}: RouteMapPreviewProps) {
  const etaMins = Math.max(4, Math.round(distanceKm * 2.4));

  return (
    <div className="rounded-2xl overflow-hidden border border-slate-800 bg-slate-950 text-white shadow-xl">
      <div className="px-5 py-3.5 bg-slate-900/90 border-b border-slate-800 flex items-center justify-between">
        <div className="flex items-center gap-2 text-xs font-semibold text-emerald-400">
          <Radio className="h-4 w-4 animate-pulse" />
          LIVE ROUTE &amp; 5KM DRIVER RADAR
        </div>
        <div className="flex items-center gap-3 text-xs text-slate-300">
          <span>
            Distance: <strong className="text-white">{distanceKm.toFixed(1)} km</strong>
          </span>
          <span>
            ETA: <strong className="text-amber-400">{etaMins} mins</strong>
          </span>
        </div>
      </div>

      {/* Visual SVG City Grid & Route */}
      <div className="relative h-64 bg-slate-950 overflow-hidden">
        <svg viewBox="0 0 600 260" className="w-full h-full">
          <defs>
            <pattern id="cityGrid" width="30" height="30" patternUnits="userSpaceOnUse">
              <path d="M 30 0 L 0 0 0 30" fill="none" stroke="rgba(148, 163, 184, 0.1)" strokeWidth="1" />
            </pattern>
            <linearGradient id="routeGrad" x1="0%" y1="0%" x2="100%" y2="0%">
              <stop offset="0%" stopColor="#10B981" />
              <stop offset="100%" stopColor="#FACC15" />
            </linearGradient>
          </defs>

          <rect width="600" height="260" fill="url(#cityGrid)" />

          {/* Roads */}
          <path d="M 0 190 Q 250 150 600 180" stroke="rgba(148,163,184,0.16)" strokeWidth="10" fill="none" />
          <path d="M 140 0 Q 170 130 220 260" stroke="rgba(148,163,184,0.14)" strokeWidth="8" fill="none" />
          <path d="M 410 0 Q 380 120 450 260" stroke="rgba(148,163,184,0.14)" strokeWidth="8" fill="none" />

          {/* 5km Radar Ring around Pickup */}
          <circle cx="150" cy="145" r="78" fill="rgba(16, 185, 129, 0.08)" stroke="rgba(16, 185, 129, 0.35)" strokeDasharray="5 5" strokeWidth="1.5" />
          <circle cx="150" cy="145" r="42" fill="rgba(16, 185, 129, 0.1)" stroke="rgba(16, 185, 129, 0.25)" strokeWidth="1" />

          {/* Glowing Route Curve */}
          <path
            d="M 150 145 Q 300 45 460 110"
            fill="none"
            stroke="url(#routeGrad)"
            strokeWidth="4"
            strokeLinecap="round"
            strokeDasharray="8 6"
          />

          {/* Nearby Drivers plotted inside radar */}
          {nearbyDrivers.slice(0, 6).map((drv, idx) => {
            const angle = (idx * 65 + 25) * (Math.PI / 180);
            const r = 34 + (idx % 3) * 14;
            const cx = 150 + Math.cos(angle) * r;
            const cy = 145 + Math.sin(angle) * r;
            return (
              <g key={drv.driverId}>
                <circle cx={cx} cy={cy} r="9" fill="#FACC15" opacity="0.25" />
                <circle cx={cx} cy={cy} r="5" fill="#FACC15" stroke="#0F172A" strokeWidth="1.5" />
              </g>
            );
          })}

          {/* Pickup Marker */}
          <circle cx="150" cy="145" r="14" fill="#10B981" opacity="0.25" />
          <circle cx="150" cy="145" r="7" fill="#10B981" stroke="#FFFFFF" strokeWidth="2.5" />

          {/* Drop Marker */}
          <circle cx="460" cy="110" r="14" fill="#FACC15" opacity="0.25" />
          <circle cx="460" cy="110" r="7" fill="#F59E0B" stroke="#FFFFFF" strokeWidth="2.5" />
        </svg>

        {/* Labels Overlay */}
        <div className="absolute bottom-3 left-3 right-3 flex flex-wrap items-center justify-between gap-2 bg-slate-900/90 backdrop-blur-md border border-slate-800 rounded-xl px-3.5 py-2.5 text-xs">
          <div className="flex items-center gap-2 min-w-0">
            <Navigation className="h-3.5 w-3.5 text-emerald-400 shrink-0" />
            <span className="truncate font-medium text-slate-200">
              {pickupLabel} ({pickupLat.toFixed(3)}, {pickupLon.toFixed(3)})
            </span>
          </div>
          <div className="flex items-center gap-2 min-w-0">
            <MapPin className="h-3.5 w-3.5 text-amber-400 shrink-0" />
            <span className="truncate font-medium text-slate-200">
              {dropLabel} ({destLat.toFixed(3)}, {destLon.toFixed(3)})
            </span>
          </div>
        </div>
      </div>

      <div className="px-5 py-3 bg-slate-900/60 flex items-center justify-between text-xs text-slate-400">
        <span>
          <strong className="text-amber-400">{nearbyDrivers.length}</strong> online captain(s) inside 5 km radar
        </span>
        <span>Haversine live matching enabled</span>
      </div>
    </div>
  );
}
