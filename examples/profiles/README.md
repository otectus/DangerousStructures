# Example structure profiles

Drop any of these into a datapack at:

```
data/<your_namespace>/dangerousstructures/profiles/<name>.json
```

They are **not** shipped inside the mod jar, so nothing here is active until you install it.
Any datapack works, including the global loaders most packs already have (Paxi's
`config/paxi/datapacks/`, or Moonlight's `moonlight-global-datapacks/`).

Run `/ds profile` while standing inside a structure to see which profiles matched and what
the merged result was. Run `/reload` to apply changes without restarting.

Every field except the matcher is optional; anything you leave out falls through to the
server config.
