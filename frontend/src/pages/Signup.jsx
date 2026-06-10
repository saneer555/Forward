import React, { useState } from 'react';

export function Signup() {
  const [email, setEmail] = useState('');
  const [name, setName] = useState('');
  const [submitted, setSubmitted] = useState(false);

  const handleSubmit = (e) => {
    e.preventDefault();
    // stub: in real app, call API
    setSubmitted(true);
  };

  return (
    <div className="min-h-screen flex items-center justify-center px-8 py-12">
      <div className="max-w-md w-full">
        <h2 className="text-2xl font-semibold mb-4">Create an account</h2>
        {!submitted ? (
          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label className="block text-sm mb-1">Full name</label>
              <input value={name} onChange={(e) => setName(e.target.value)} required className="w-full rounded-md px-3 py-2 bg-transparent border border-[color:var(--fg-color)]/10" />
            </div>
            <div>
              <label className="block text-sm mb-1">Email</label>
              <input value={email} onChange={(e) => setEmail(e.target.value)} required type="email" className="w-full rounded-md px-3 py-2 bg-transparent border border-[color:var(--fg-color)]/10" />
            </div>
            <button type="submit" className="w-full rounded-full py-2 liquid-glass">Sign up</button>
          </form>
        ) : (
          <div className="p-6 rounded-lg liquid-glass text-center">
            <div className="mb-2">Thanks for signing up, we'll be in touch!</div>
          </div>
        )}
      </div>
    </div>
  );
}

