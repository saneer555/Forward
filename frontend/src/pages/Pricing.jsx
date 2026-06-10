import React from 'react';

export function Pricing() {
  return (
    <div className="min-h-screen flex items-center justify-center px-8 py-12">
      <div className="max-w-4xl w-full">
        <h2 className="text-3xl font-semibold mb-6">Pricing</h2>
        <p className="mb-6 text-[color:var(--fg-color)]/80">Choose a plan that fits your organization's needs. All plans include enterprise-grade security, integrations, and 24/7 support.</p>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
          <div className="p-6 rounded-xl liquid-glass">
            <div className="text-sm text-[color:var(--fg-color)]/60">Starter</div>
            <div className="text-2xl font-bold mt-4">$49</div>
            <div className="mt-3 text-sm">Per month • up to 3 seats</div>
            <ul className="mt-4 text-sm space-y-2 text-[color:var(--fg-color)]/70">
              <li>Core document ingestion</li>
              <li>Basic AI parsing</li>
              <li>Email support</li>
            </ul>
            <button className="mt-6 w-full rounded-full py-3 liquid-glass">Get started</button>
          </div>

          <div className="p-6 rounded-xl liquid-glass border-2 border-[color:var(--fg-color)]/6">
            <div className="text-sm text-[color:var(--fg-color)]/60">Pro</div>
            <div className="text-2xl font-bold mt-4">$199</div>
            <div className="mt-3 text-sm">Per month • up to 25 seats</div>
            <ul className="mt-4 text-sm space-y-2 text-[color:var(--fg-color)]/70">
              <li>Everything in Starter</li>
              <li>Advanced AI orchestration</li>
              <li>Priority support</li>
            </ul>
            <button className="mt-6 w-full rounded-full py-3 liquid-glass">Try Pro</button>
          </div>

          <div className="p-6 rounded-xl liquid-glass">
            <div className="text-sm text-[color:var(--fg-color)]/60">Enterprise</div>
            <div className="text-2xl font-bold mt-4">Custom</div>
            <div className="mt-3 text-sm">Contact us for pricing</div>
            <ul className="mt-4 text-sm space-y-2 text-[color:var(--fg-color)]/70">
              <li>Dedicated onboarding</li>
              <li>SAML/SCIM & advanced security</li>
              <li>Custom integrations</li>
            </ul>
            <button className="mt-6 w-full rounded-full py-3 liquid-glass">Contact Sales</button>
          </div>
        </div>
      </div>
    </div>
  );
}

