import React, { useEffect, useRef, useState } from 'react';
import logo from '../assets/logo.svg';

const VIDEO_SRC = 'https://d8j0ntlcm91z4.cloudfront.net/user_38xzZboKViGWJOttwIXH07lWA1P/hf_20260328_065045_c44942da-53c6-4804-b734-f9e07fc22e08.mp4';

export function Landing() {
  const videoRef = useRef(null);
  const rafRef = useRef(null);
  const [videoOpacity, setVideoOpacity] = useState(0);
  const fadingOutRef = useRef(false);
  const parallaxRef = useRef({ x: 0, y: 0 });

  useEffect(() => {
    const video = videoRef.current;
    if (!video) return;

    let fadeStartTime = null;
    let fadeDuration = 500; // ms

    const fadeTo = (from, to, duration) => {
      cancelAnimationFrame(rafRef.current);
      fadeStartTime = performance.now();
      const step = (now) => {
        const t = Math.min(1, (now - fadeStartTime) / duration);
        const v = from + (to - from) * t;
        setVideoOpacity(v);
        if (t < 1) {
          rafRef.current = requestAnimationFrame(step);
        }
      };
      rafRef.current = requestAnimationFrame(step);
    };

    const handlePlay = () => {
      // fade in over 0.5s
      fadingOutRef.current = false;
      fadeTo(0, 1, fadeDuration);
    };

    const handleTimeUpdate = () => {
      if (!video.duration || fadingOutRef.current) return;
      if (video.duration - video.currentTime <= 0.5) {
        // start fade out to 0 over 0.5s
        fadingOutRef.current = true;
        fadeTo(1, 0, fadeDuration);
      }
    };

    const handleEnded = () => {
      // reset opacity and replay after 100ms
      setVideoOpacity(0);
      setTimeout(() => {
        // play from 0
        try {
          video.currentTime = 0;
          video.play();
        } catch (e) {
          // ignore
        }
      }, 100);
    };

    video.addEventListener('play', handlePlay);
    video.addEventListener('timeupdate', handleTimeUpdate);
    video.addEventListener('ended', handleEnded);

    // start autoplay if allowed
    video.muted = true; // ensure autoplay
    video.play().catch(() => {
      // user agent may block autoplay; still keep controls off but leave opacity 0
    });

    return () => {
      video.removeEventListener('play', handlePlay);
      video.removeEventListener('timeupdate', handleTimeUpdate);
      video.removeEventListener('ended', handleEnded);
      cancelAnimationFrame(rafRef.current);
    };
  }, []);

  useEffect(() => {
    const handleMove = (e) => {
      const cx = window.innerWidth / 2;
      const cy = window.innerHeight / 2;
      const dx = (e.clientX - cx) / cx; // -1 .. 1
      const dy = (e.clientY - cy) / cy;
      parallaxRef.current = { x: dx, y: dy };
      // update transforms
      const blur = document.querySelector('.hero-blur');
      const hero = document.querySelector('.hero-headline');
      const videoEl = document.querySelector('video');
      if (blur) {
        blur.style.transform = `translate3d(${dx * 12}px, ${dy * 8}px, 0) scale(1.02)`;
      }
      if (hero) {
        hero.style.transform = `translate3d(${dx * 18}px, ${dy * 12}px, 30px) rotateX(${dy * 3}deg) rotateY(${dx * 6}deg)`;
      }
      if (videoEl) {
        videoEl.style.transform = `scale(1.02) translate3d(${dx * 6}px, ${dy * 4}px, 0)`;
      }
    };
    window.addEventListener('mousemove', handleMove);
    return () => window.removeEventListener('mousemove', handleMove);
  }, []);

  const navItems = [
    { label: 'Features', hasChevron: true },
    { label: 'Solutions' },
    { label: 'Plans' },
    { label: 'Pricing' },
  ];

  const logos = ['Vortex','Nimbus','Prysma','Cirrus','Kynder','Halcyn'];


  return (
    <div className="min-h-screen flex flex-col hero-overflow-visible relative">
      {/* Video wrapper */}
      <div className="absolute inset-0 w-full h-full overflow-hidden pointer-events-none">
        <video
          ref={videoRef}
          src={VIDEO_SRC}
          className="absolute inset-0 w-full h-full object-cover"
          playsInline
          muted
          preload="auto"
        />
      </div>

      {/* Blurred overlay shape centered behind content */}
      <div className="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 w-[984px] h-[527px] opacity-90 bg-gray-950 blur-[82px] pointer-events-none z-0 hero-blur" />

      {/* Content */}
      <div className="relative z-10 w-full">
        {/* Navbar (mobile/nav fallback for landing) */}
        <header className="w-full py-5 px-8 flex items-center justify-between">
          <div className="flex items-center gap-6">
            <img src={logo} alt="gebmaat" style={{ height: 32 }} />
            <nav className="hidden md:flex gap-6 items-center">
              {navItems.map((n) => (
                <button key={n.label} className="text-[color:var(--fg-color)]/90 hover:opacity-80 transition flex items-center gap-2">
                  <span>{n.label}</span>
                  {n.hasChevron && (
                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg"><path d="M6 9l6 6 6-6" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" /></svg>
                  )}
                </button>
              ))}
            </nav>
          </div>

            <div className="flex items-center gap-4">
            <a href="/signup" className="rounded-full px-4 py-2 text-sm liquid-glass text-[color:var(--fg-color)]/90">Sign Up</a>
          </div>
        </header>
        <div className="w-full h-[1px] mt-[3px] bg-gradient-to-r from-transparent via-[color:var(--fg-color)]/20 to-transparent" />

        {/* Hero area */}
        <div className="flex-1 flex items-center justify-center px-8 py-12 min-h-[calc(100vh-84px)]">
          <div className="max-w-6xl w-full mx-auto text-center">
            <h1 className="mx-auto hero-headline" style={{ fontFamily: 'General Sans, system-ui', transformStyle: 'preserve-3d', transition: 'transform 220ms ease-out' }}>
              <span className="block text-[160px] md:text-[220px] font-normal leading-[1.02] tracking-[-0.024em]" style={{ transition: 'transform 220ms ease-out' }}>
                <span style={{ color: 'var(--fg-color)' }}>gebmaat </span>
                <span style={{ backgroundImage: 'linear-gradient(to left, #00F2FE, #4FACFE)', WebkitBackgroundClip: 'text', backgroundClip: 'text', color: 'transparent' }}>OS</span>
              </span>
            </h1>
            <div className="mt-2 text-sm text-[color:var(--fg-color)]/70">AI-native document orchestration for freight forwarders</div>
            <p className="mt-[9px] text-lg leading-8 max-w-md mx-auto" style={{ color: 'var(--hero-sub-color)', opacity: 0.9 }}>
              Automate email ingestion, extract fields, match templates and generate compliant documents — all with a single-table orchestrator built for small teams.
            </p>
            <div className="mt-[25px]">
              <button className="rounded-full px-[29px] py-[24px] liquid-glass text-[color:var(--fg-color)]/95 font-semibold">Schedule a Consult</button>
            </div>
          </div>
        </div>

        {/* Marquee */}
        <div className="pb-10">
          <div className="max-w-5xl mx-auto flex items-center gap-12">
            <div className="text-[color:var(--fg-color)]/50 text-sm">Relied on by brands / across the globe</div>
            <div className="flex-1 overflow-hidden">
              <div className="flex gap-16 items-center whitespace-nowrap will-change-transform" style={{ animation: 'marquee-left 20s linear infinite' }}>
                {/* duplicate logos for seamless loop */}
                {[...logos, ...logos].map((name, idx) => (
                  <div key={idx} className="flex items-center gap-3">
                    <div className="w-6 h-6 rounded-lg liquid-glass flex items-center justify-center text-sm font-semibold">{name[0]}</div>
                    <div className="text-base font-semibold text-[color:var(--fg-color)]">{name}</div>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Inline style for video opacity since it's managed by React state */}
      <style>{`
        video{ opacity: ${videoOpacity}; transition: opacity 0.0s linear; }
      `}</style>
    </div>
  );
}


