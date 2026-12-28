# Biomorphosis development rules

- Follow the original Java style in branch `1.21.1`.
- Use tabs for indentation and put opening braces on a new line.
- Wrap call chains with the dot at the end of the previous line.
- Expand methods and constructors over multiple lines, with opening braces on a new line. Put method annotations on separate lines.
- **Do not use braces for single-statement control flow bodies.** This applies to `if`, `else`, `for`, `while` and similar constructs.
- Always place the single statement on the next line, indented with a tab.
- Use braces only when the body contains multiple statements or when required to preserve correct control flow (e.g., avoiding dangling `else` ambiguity).
- Never add braces to an existing single-statement control flow body unless strictly necessary for correctness. When modifying code, remove unnecessary braces from affected control flow statements.
- This rule takes precedence over general Java formatting conventions and standard formatter preferences.
Example: 
```java
if (condition)
    doSomething();

for (Item item : items)
    process(item);

if (condition)
    doSomething();
else
    doSomethingElse();

if (condition)
{
    doSomething();
    doSomethingElse();
}
```
- Add the project's author, creation date, copyright and `Arc's License of Common Sense` header. Preserve existing authors/dates; use verified Git history for migrated files.
- Check each new package for `package-info.java` with `ParametersAreNonnullByDefault`, `MethodsReturnNonnullByDefault` and `FieldsAreNonnullByDefault`. Declare real nullable values with `@Nullable`; avoid duplicate package descriptions when Common is included in loader builds.
- Preserve useful Javadoc, annotations and logical import groups; do not replace imports with wildcards just for formatting.
- Formatting tasks must preserve logic, public API and runtime behavior.
- Reuse existing helpers and utilities from the `util` packages instead of duplicating their logic. Check for a suitable utility before implementing new helper code.
- Extend existing utilities when appropriate, and add new classes to the relevant `util` package when reusable functionality has no suitable home.
- Feel free to use `static` nested classes to group closely related utility methods by topic, such as `MathHelper.ColorHelper`. Prefer cohesive, discoverable grouping over scattering related helpers across unrelated classes.

## Java local variable types

- Use explicit types for all new or modified local variable declarations, including loop variables and try-with-resources declarations. Do not use `var` for lambda parameters.
- Allow `var` only in these two cases:
  - The code requires an inferred type that Java cannot express explicitly, such as an anonymous class with additional methods used through the variable.
  - In an enhanced `for` loop, a deeply nested generic element type would make the loop header hard to read. For example, use `var` for `Map.Entry<ResourceLocation, List<Pair<BlockPos, BlockState>>>` if needed.
- An obvious initializer, a long class name or existing uses of `var` do not justify an exception.
- When editing an existing `var` declaration, use an explicit type unless an exception applies. Preserve generic arguments, overload resolution and runtime behavior. Leave unrelated declarations unchanged.
- Before finishing, review the Java diff and verify that each new or modified use of `var` meets one of the two exceptions.
