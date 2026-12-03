import { createInterpolateHandler, defaultInterpolateAuth } from "./handler.ts";

Deno.serve(createInterpolateHandler({ authenticate: defaultInterpolateAuth }));
