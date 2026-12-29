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

## Architecture and abstractions

- Apply these rules to features, bug fixes and refactoring. Keep formatting-only changes limited to formatting.
- Before writing code, inspect related implementations, interfaces, base classes, components and utilities. Identify the shared algorithm and the steps that vary by object.
- Give each shared behavior one owner. Move as much common logic as the owner's contract supports into that abstraction. Extend an existing abstraction when the behavior fits its responsibility.
- Follow SOLID principles. Keep responsibilities focused, preserve each contract across implementations and make shared systems depend on narrow interfaces.

### Interfaces and composition

- Define a small interface for each independent capability. Require only the operations and data that the capability needs.
- Use Java default methods for shared algorithms that depend only on the interface contract. Keep implementation details and casts to concrete types out of these methods.
- Prefer composition when capabilities vary independently. If two objects share only one behavior, extract that behavior into an interface or reusable component.
- Use a component when a capability needs its own mutable state or lifecycle. Use strategies or predicates for rules that callers can replace independently.

### Abstract classes and concrete implementations

- Use an abstract class when related objects share state, lifecycle management or an execution sequence.
- Use the Template Method pattern for a fixed sequence. Implement the sequence once and expose narrow protected methods for the steps that vary. Make the coordinating method final when overriding it could break an invariant.
- Keep concrete implementations focused on configuration, dependencies, component selection and behavior unique to the object.
- Centralize common validation, progress tracking, resource handling, serialization and synchronization in the abstractions that own the relevant state or behavior.
- For example, if several machines follow the same recipe cycle, implement that cycle once. Each machine supplies its recipe type, processing parameters and any unique processing steps.

### Extension and refactoring

- Design extension points so a new implementation normally requires only its own code and registration. Avoid changes to existing implementations.
- Prefer polymorphism, strategies or registries when shared code would otherwise need an `instanceof` chain or a switch over concrete types.
- When changing behavior, remove duplication in the affected code. Make the necessary structural changes even if they increase the diff. Keep unrelated refactoring out of scope.
- Avoid universal base classes, deep inheritance chains, trivial wrappers and interfaces that only repeat a concrete API without serving a distinct purpose.
- Keep code readable and preserve runtime performance, especially in tick and render loops. Do not split classes solely to reduce their line count.

### Mandatory architectural review

Before completing an implementation, review the diff and resolve issues within the task scope.

- Can a concrete class delegate any shared logic to an existing abstraction?
- Can a default method implement a common algorithm using only the interface contract?
- Does each concrete class contain only the configuration, wiring and behavior specific to that object?
- Can another implementation reuse the algorithm without copying code or changing existing implementations?
- Can independently configurable behavior move into a separate component or strategy?
- Do shared systems operate without knowledge of specific implementations?
- Does each abstraction have a clear responsibility and a practical benefit?
