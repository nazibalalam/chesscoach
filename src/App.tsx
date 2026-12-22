import React from 'react';

export function App() {
  return (
    <main className="min-h-screen bg-[#1e1d1a] text-[#e8e5df] px-6 py-12 flex items-center justify-center">
      <div className="max-w-xl w-full space-y-6">
        <div className="space-y-2 border-b border-[#34322d] pb-5">
          <p className="text-xs font-medium text-[#8cc152]">Chess Coach 2.0 · Android Port</p>
          <h1 className="text-3xl font-semibold tracking-tight text-[#f5f2ec]">
            Workspace Ready for Conversion
          </h1>
          <p className="text-sm leading-relaxed text-[#b9b4aa]">
            The development server is running. Review the Android implementation plan in the
            approval panel to begin extracting the C++ chess session and scaffolding the Kotlin
            and Jetpack Compose application.
          </p>
        </div>

        <dl className="grid grid-cols-2 gap-x-8 gap-y-4 text-sm">
          <div>
            <dt className="text-xs text-[#8d887e]">Distribution</dt>
            <dd className="mt-1 font-medium text-[#e8e5df]">Sideload first, Play later</dd>
          </div>
          <div>
            <dt className="text-xs text-[#8d887e]">Layout Target</dt>
            <dd className="mt-1 font-medium text-[#e8e5df]">Phone first, portrait</dd>
          </div>
          <div>
            <dt className="text-xs text-[#8d887e]">Minimum Android</dt>
            <dd className="mt-1 font-medium text-[#e8e5df]">Android 10 (API 29)</dd>
          </div>
          <div>
            <dt className="text-xs text-[#8d887e]">Native Core</dt>
            <dd className="mt-1 font-medium text-[#e8e5df]">C++17 + JNI + Stockfish</dd>
          </div>
        </dl>
      </div>
    </main>
  );
}

export default App;
