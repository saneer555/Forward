import React, { useEffect, useState } from 'react';

export function Audit() {
  const [logs] = useState([
    { id: 1, action: 'UPLOAD', entity: 'document', user: 'alice@gebmaat.local', time: '2m ago' },
    { id: 2, action: 'OCR', entity: 'document', user: 'worker-1', time: '1m ago' },
    { id: 3, action: 'GENERATION', entity: 'document', user: 'system', time: 'just now' },
  ]);

  useEffect(() => {
    // small decorative animation trigger
    const interval = setInterval(() => {
      const el = document.querySelectorAll('.pulse-anim');
      el.forEach((e) => e.classList.toggle('opacity-80'));
    }, 1500);
    return () => clearInterval(interval);
  }, []);

  return (
    <div className="min-h-screen flex flex-col items-center justify-start py-12 px-6">
      <div className="w-full max-w-6xl">
        <div className="flex items-center justify-between mb-8">
          <div>
            <h1 className="text-4xl font-bold" style={{ color: 'var(--fg-color)' }}>Audit & Activity</h1>
            <p className="text-sm mt-1 text-[color:var(--fg-color)]/70">Realtime audit stream with animated insights</p>
          </div>
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-full liquid-glass flex items-center justify-center pulse-anim">A</div>
            <div className="w-10 h-10 rounded-full liquid-glass flex items-center justify-center pulse-anim">G</div>
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-6 mb-8">
          <div className="p-6 rounded-xl liquid-glass">
            <div className="text-sm text-[color:var(--fg-color)]/60">Documents Processed</div>
            <div className="text-3xl font-bold mt-2">128</div>
            <div className="h-24 mt-4 bg-gradient-to-r from-indigo-600/20 to-pink-500/20 rounded-md animate-pulse" />
          </div>

          <div className="p-6 rounded-xl liquid-glass">
            <div className="text-sm text-[color:var(--fg-color)]/60">Avg Confidence</div>
            <div className="text-3xl font-bold mt-2">91%</div>
            <div className="h-24 mt-4 bg-gradient-to-r from-green-400/20 to-yellow-400/20 rounded-md animate-pulse" />
          </div>

          <div className="p-6 rounded-xl liquid-glass">
            <div className="text-sm text-[color:var(--fg-color)]/60">Failures (24h)</div>
            <div className="text-3xl font-bold mt-2">3</div>
            <div className="h-24 mt-4 bg-gradient-to-r from-red-500/20 to-orange-400/20 rounded-md animate-pulse" />
          </div>
        </div>

        <div className="p-6 rounded-xl liquid-glass">
          <div className="text-sm text-[color:var(--fg-color)]/60 mb-4">Activity Stream</div>
          <div className="space-y-3">
            {logs.map((l) => (
              <div key={l.id} className="flex items-center justify-between">
                <div className="flex items-center gap-4">
                  <div className="w-10 h-10 rounded-lg liquid-glass flex items-center justify-center font-semibold">{l.user[0].toUpperCase()}</div>
                  <div>
                    <div className="font-medium text-[color:var(--fg-color)]">{l.action} • {l.entity}</div>
                    <div className="text-xs text-[color:var(--fg-color)]/60">{l.user} — {l.time}</div>
                  </div>
                </div>
                <div className="text-sm text-[color:var(--fg-color)]/60">View</div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}

