# Architecture decisions

This directory records decisions that constrain more than one module or
runtime boundary. Each record states the context, the selected contract, the
alternatives rejected, and the conditions for revisiting the decision.

| Record | Subject | Status |
|---|---|---|
| [0001-dictionary-pack-mapping-ownership.md](0001-dictionary-pack-mapping-ownership.md) | Dictionary pack ownership, accessor semantics, and why the loader keeps an owned buffer instead of mapping the pack | Accepted; mapping deferred |
