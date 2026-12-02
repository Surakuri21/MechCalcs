import { createTablesHandler, defaultTablesAuth } from "./handler.ts";

Deno.serve(createTablesHandler({ authenticate: defaultTablesAuth }));
