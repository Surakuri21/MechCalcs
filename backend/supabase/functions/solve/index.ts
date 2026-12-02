import { createSolveHandler, defaultSolveAuth } from "./handler.ts";

Deno.serve(createSolveHandler({ authenticate: defaultSolveAuth }));
