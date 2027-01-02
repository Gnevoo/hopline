# Third-party notices

Hopline is licensed under the GNU LGPL, version 3 (see LICENSE and licenses/GPL-3.0.txt). Parts of it follow, or were written from, the work below.

## iroh / iroh-relay — n0, inc.

`src/main/kotlin/dev/hopline/p2p/relay/` is a from-scratch Kotlin client for the iroh relay
protocol (iroh-relay 1.4.1), so that Hopline can use relays run for iroh, including n0's public
relays. Its frame layout, handshake, keepalive timings and the idea of preferring a direct path
over the relay follow iroh. Source: https://github.com/n0-computer/iroh (dual-licensed MIT or
Apache-2.0; used here under MIT).

By default Hopline connects to n0's public relays (`*.relay.n0.iroh.link`). n0 provides them free
for development and hobby use, rate limited and without an uptime guarantee:
https://docs.iroh.computer/iroh-services/relays/public . They can be replaced with a self-hosted
iroh-relay or a paid relay (see the README).

```
Copyright 2025 N0, INC.

Permission is hereby granted, free of charge, to any
person obtaining a copy of this software and associated
documentation files (the "Software"), to deal in the
Software without restriction, including without
limitation the rights to use, copy, modify, merge,
publish, distribute, sublicense, and/or sell copies of
the Software, and to permit persons to whom the Software
is furnished to do so, subject to the following
conditions:

The above copyright notice and this permission notice
shall be included in all copies or substantial portions
of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF
ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED
TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A
PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT
SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY
CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER
DEALINGS IN THE SOFTWARE.
```

## BLAKE3 — the BLAKE3 authors

`src/main/kotlin/dev/hopline/util/Blake3.kt` is written from the BLAKE3 specification and its
reference implementation, https://github.com/BLAKE3-team/BLAKE3, released into the public domain
under CC0 1.0 (or, at your option, Apache-2.0 or Apache-2.0 with LLVM exceptions).

## Kotlin standard library — JetBrains s.r.o. and contributors

The Forge jars up to Minecraft 1.19.4 contain the parts of the Kotlin standard library that
Hopline uses, moved to the package `dev.hopline.shadow.kotlin`. Source:
https://github.com/JetBrains/kotlin . Licensed under the Apache License, Version 2.0:
https://www.apache.org/licenses/LICENSE-2.0

## Bouncy Castle — The Legion of the Bouncy Castle Inc.

The jars up to Minecraft 1.16.5 contain the parts of Bouncy Castle (X25519, Ed25519 and ChaCha20-Poly1305, which
Java 8 lacks, and AES-GCM, which its early updates limit to 128 bits) that Hopline uses, moved to the package `dev.hopline.shadow.bouncycastle`.
Source: https://github.com/bcgit/bc-java . Licensed under the Bouncy Castle Licence (MIT):

```
Copyright (c) 2000-2026 The Legion of the Bouncy Castle Inc. (https://www.bouncycastle.org).

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
associated documentation files (the "Software"), to deal in the Software without restriction,
including without limitation the rights to use, copy, modify, merge, publish, distribute,
sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions: The above copyright notice and this
permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT
OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
```

## Brigadier — Microsoft Corporation

The Forge 1.7.10 and 1.12.2 jars contain Brigadier, the command library that Minecraft itself has included since
1.13, moved to the package `dev.hopline.shadow`. Source: https://github.com/Mojang/brigadier . Licensed
under the MIT License:

```
Copyright (c) Microsoft Corporation. All rights reserved.

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and
associated documentation files (the "Software"), to deal in the Software without restriction,
including without limitation the rights to use, copy, modify, merge, publish, distribute,
sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial
portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT
NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM,
DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT
OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
```

## Root certificates

`assets/hopline/certs/extra-roots.pem` (1.7.10, 1.12.2 and 1.16.5 jars only) holds public root certificates of Amazon,
DigiCert, Google Trust Services, ISRG (Let's Encrypt) and USERTrust, because old Java 8 runtimes do
not know them and could not connect to the relays.

## P2PC — Tyuanfang

The relay-backed design (start over a relay, move to a direct path when hole punching works, show
direct/relay and latency) was inspired by P2PC, https://github.com/Tyuanfang/P2PClient (MIT). No
P2PC code is included.

## KCP — Lin Wei (skywind3000)

`src/main/kotlin/dev/hopline/p2p/Kcp.kt` is a Kotlin port of KCP. Source: https://github.com/skywind3000/kcp . Licensed under
the MIT License:

```
Copyright (c) 2017 Lin Wei / skywind3000

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Hopline up to 1.2.3, and the Forge 1.20.1 port — Gnevoo and Caracol-turbo

Hopline was released under the MIT License up to version 1.2.3, and those versions stay under it. The
Forge 1.20.1 port (`src/main/java/dev/hopline/forge/` and related changes) was contributed by Caracol-turbo
under that license, whose notice is kept here:

```
MIT License

Copyright (c) 2026 Gnevoo

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Mixin — SpongePowered

The Forge jar for 1.13.2 contains Mixin 0.8.2, unchanged except that its annotation processor is left out.
Source: https://github.com/SpongePowered/Mixin . Licensed under the MIT License:

```
Copyright (c) SpongePowered <https://www.spongepowered.org>
Copyright (c) contributors

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in
all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
THE SOFTWARE.
```

## ASM — INRIA, France Telecom

The Forge jar for 1.13.2 contains asm-util and asm-analysis 6.2, which Mixin needs and Forge leaves out.
Source: https://gitlab.ow2.org/asm/asm . Licensed under the 3-Clause BSD License:

```
ASM: a very small and fast Java bytecode manipulation framework
Copyright (c) 2000-2011 INRIA, France Telecom
All rights reserved.

Redistribution and use in source and binary forms, with or without
modification, are permitted provided that the following conditions
are met:
1. Redistributions of source code must retain the above copyright
   notice, this list of conditions and the following disclaimer.
2. Redistributions in binary form must reproduce the above copyright
   notice, this list of conditions and the following disclaimer in the
   documentation and/or other materials provided with the distribution.
3. Neither the name of the copyright holders nor the names of its
   contributors may be used to endorse or promote products derived from
   this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE
LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF
THE POSSIBILITY OF SUCH DAMAGE.
```
