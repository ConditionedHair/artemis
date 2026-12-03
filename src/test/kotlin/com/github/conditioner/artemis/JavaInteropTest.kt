package com.github.conditioner.artemis

import com.github.conditioner.artemis.ui.control.ColorPicker
import com.github.conditioner.artemis.ui.control.CycleButton
import com.github.conditioner.artemis.ui.control.HorizontalSlider
import com.github.conditioner.artemis.ui.control.KeyBindingField
import com.github.conditioner.artemis.ui.control.TextField
import com.github.conditioner.artemis.ui.control.ToggleSwitch
import com.github.conditioner.artemis.ui.control.VerticalSlider
import com.github.conditioner.artemis.ui.element.StatefulElement
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import javax.tools.ToolProvider
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Compiles real Java callers so Kotlin fixtures cannot mask JVM generic/varargs drift. */
class JavaInteropTest {
    @Rule @JvmField val temporary = TemporaryFolder()

    @Test
    fun javaWidgetsCanOverrideStateRestorationWithoutWildcardClashes() {
        compileAndRun(
            "WidgetExtension",
            """
            import java.awt.Color;
            import java.util.*;
            import com.github.conditioner.artemis.ui.element.StatefulElement;
            import com.github.conditioner.artemis.ui.control.*;
            public class WidgetExtension {
                static class State implements StatefulElement {
                    public StatefulElement restoreState(List<Object> state) { return this; }
                    public List<Object> captureState() { return new ArrayList<Object>(); }
                }
                static class Field extends TextField {
                    Field() { super("field", 0, 0, 1, 1, Color.WHITE, "placeholder"); }
                    @Override public TextField restoreState(List<Object> state) {
                        return super.restoreState(state);
                    }
                }
                static <T> void rejectsNullWithoutMutation(InputControl<T> control, T expected) {
                    try {
                        control.setValue(null);
                        throw new AssertionError("null value accepted");
                    } catch (NullPointerException expectedFailure) {
                        if (!expected.equals(control.getValue()))
                            throw new AssertionError("rejected value mutated state");
                    }
                }
                public static void run() throws Exception {
                    Field field = new Field();
                    field.restoreState(Arrays.<Object>asList("saved", true));
                    if (!"saved".equals(field.getValue())) throw new AssertionError("state lost");
                    new State().restoreState(Collections.<Object>emptyList());
                    field.setValue("assigned");
                    if (!"assigned".equals(field.getValue())) throw new AssertionError("setter lost value");
                    rejectsNullWithoutMutation(field, "assigned");

                    HorizontalSlider horizontal = new HorizontalSlider("h", 0, 0, 1, 1, Color.WHITE);
                    VerticalSlider vertical = new VerticalSlider("v", 0, 0, 1, 1, Color.WHITE);
                    CycleButton cycle = new CycleButton("c", 0, 0, 1, 1, Color.WHITE, 3);
                    ToggleSwitch toggle = new ToggleSwitch("t", 0, 0, 1, 1, Color.WHITE, 0, 10);
                    horizontal.setValue(0.25);
                    vertical.setValue(0.75);
                    cycle.setValue(2);
                    toggle.setValue(1);
                    if (horizontal.getValue() != 0.25 || vertical.getValue() != 0.75
                            || cycle.getValue() != 2 || toggle.getValue() != 1)
                        throw new AssertionError("numeric property accessors lost values");
                    rejectsNullWithoutMutation(horizontal, 0.25);
                    rejectsNullWithoutMutation(vertical, 0.75);
                    rejectsNullWithoutMutation(cycle, 2);
                    rejectsNullWithoutMutation(toggle, 1);
                    if (InputControl.class.getMethod("setValue", Object.class).getReturnType() != void.class)
                        throw new AssertionError("property setters must return void");
                }
            }
            """
                .trimIndent(),
        )
        for (type in
            listOf(
                StatefulElement::class.java,
                TextField::class.java,
                ToggleSwitch::class.java,
                ColorPicker::class.java,
                KeyBindingField::class.java,
                CycleButton::class.java,
                HorizontalSlider::class.java,
                VerticalSlider::class.java,
            )) {
            val method = type.getDeclaredMethod("restoreState", List::class.java)
            val parameter =
                method.genericParameterTypes.single() as java.lang.reflect.ParameterizedType
            assertEquals(
                "Java override contract for ${type.name}",
                Any::class.java,
                parameter.actualTypeArguments.single(),
            )
        }
    }

    @Test
    fun javaReflectionCallersRetainNullArrayAndVariableArityBehaviour() {
        compileAndRun(
            "ReflectionExtension",
            """
            import com.github.conditioner.artemis.reflection.*;
            public class ReflectionExtension {
                public static void run() throws Exception {
                    MethodAccess length = new MethodAccess(String.class.getDeclaredMethod("length"));
                    if (!Integer.valueOf(3).equals(length.invoke("abc", (Object[]) null)))
                        throw new AssertionError("null method arguments must mean zero arguments");
                    if (!Integer.valueOf(3).equals(length.invoke("abc")))
                        throw new AssertionError("zero-argument invocation changed");
                    MethodAccess substring = new MethodAccess(String.class.getDeclaredMethod("substring", int.class, int.class));
                    if (!"bc".equals(substring.invoke("abcd", 1, 3)))
                        throw new AssertionError("variable-arity invocation changed");
                    if (!"bc".equals(substring.invoke("abcd", new Object[] {1, 3})))
                        throw new AssertionError("array invocation changed");
                    ClassAccess string = ClassAccess.getAccess("java.lang.String");
                    if (!Integer.valueOf(3).equals(string.getMethod("length", (Class<?>[]) null).invoke("abc")))
                        throw new AssertionError("null parameter types must mean zero parameters");
                    if (!"bc".equals(string.getMethod("substring", int.class, int.class).invoke("abcd", 1, 3)))
                        throw new AssertionError("variable-arity lookup changed");
                    ClassAccess builder = ClassAccess.getAccess("java.lang.StringBuilder");
                    Object empty = builder.getConstructor((Class<?>[]) null).newInstance((Object[]) null);
                    if (!(empty instanceof StringBuilder) || ((StringBuilder) empty).length() != 0)
                        throw new AssertionError("null constructor arguments changed");
                    Object sized = builder.getConstructor(int.class).newInstance(32);
                    if (((StringBuilder) sized).capacity() != 32)
                        throw new AssertionError("variable-arity constructor changed");
                }
            }
            """
                .trimIndent(),
        )
    }

    private fun compileAndRun(name: String, source: String) {
        val directory = temporary.newFolder(name)
        val sourceFile = File(directory, "$name.java")
        Files.write(sourceFile.toPath(), source.toByteArray(StandardCharsets.UTF_8))
        val compiler =
            checkNotNull(ToolProvider.getSystemJavaCompiler()) {
                "Java interoperability tests require a JDK"
            }
        val classpath =
            listOf(StatefulElement::class.java, Unit::class.java)
                .map { File(it.protectionDomain.codeSource.location.toURI()).path }
                .distinct()
                .joinToString(File.pathSeparator)
        val diagnostics = ByteArrayOutputStream()
        val result =
            compiler.run(
                null,
                diagnostics,
                diagnostics,
                "-source",
                "8",
                "-target",
                "8",
                "-classpath",
                classpath,
                "-d",
                directory.path,
                sourceFile.path,
            )
        assertEquals(
            "Java extension compilation failed:\n${diagnostics.toString("UTF-8")}",
            0,
            result,
        )
        URLClassLoader(arrayOf(directory.toURI().toURL()), javaClass.classLoader).use { loader ->
            loader.loadClass(name).getMethod("run").invoke(null)
        }
    }
}
