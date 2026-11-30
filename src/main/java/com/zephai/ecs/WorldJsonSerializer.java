package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.Component;
import com.artemis.ComponentManager;
import com.artemis.EntitySubscription;
import com.artemis.World;
import com.artemis.utils.Bag;
import com.artemis.utils.IntBag;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class WorldJsonSerializer {

    private WorldJsonSerializer() {}

    public static String snapshot(World world) {
        Objects.requireNonNull(world);

        ComponentManager componentManager = world.getSystem(ComponentManager.class);
        EntitySubscription subscription = world.getAspectSubscriptionManager().get(Aspect.all());
        IntBag entities = subscription.getEntities();

        List<Object> entitySnapshots = new ArrayList<>();
        Bag<Component> components = new Bag<>();

        for (int i = 0; i < entities.size(); i++) {
            int entityId = entities.get(i);
            components.clear();
            componentManager.getComponentsFor(entityId, components);

            Map<String, Object> componentSnapshots = new LinkedHashMap<>();
            for (int j = 0; j < components.size(); j++) {
                Component component = components.get(j);
                componentSnapshots.put(component.getClass().getName(), snapshotFields(component));
            }

            Map<String, Object> entitySnapshot = new LinkedHashMap<>();
            entitySnapshot.put("id", entityId);
            entitySnapshot.put("components", componentSnapshots);
            entitySnapshots.add(entitySnapshot);
        }

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("entities", entitySnapshots);
        return Json.write(root);
    }

    public static Map<Integer, Integer> load(World world, String json) {
        Objects.requireNonNull(world);
        Objects.requireNonNull(json);

        clearWorld(world);

        Object parsed = Json.parse(json);
        if (!(parsed instanceof Map<?, ?> root)) {
            throw new IllegalArgumentException("Snapshot root must be a JSON object");
        }

        Object entitiesValue = root.get("entities");
        if (!(entitiesValue instanceof List<?> entitySnapshots)) {
            throw new IllegalArgumentException("Snapshot must contain an entities array");
        }

        Map<Integer, Integer> idMapping = new LinkedHashMap<>();
        for (Object entityValue : entitySnapshots) {
            if (!(entityValue instanceof Map<?, ?> entitySnapshot)) {
                throw new IllegalArgumentException("Entity entry must be a JSON object");
            }

            int oldId = ((Number) entitySnapshot.get("id")).intValue();
            int newId = world.create();
            idMapping.put(oldId, newId);

            Object componentsValue = entitySnapshot.get("components");
            if (!(componentsValue instanceof Map<?, ?> componentSnapshots)) {
                throw new IllegalArgumentException("Entity components must be a JSON object");
            }

            for (Map.Entry<?, ?> entry : componentSnapshots.entrySet()) {
                String className = (String) entry.getKey();
                Class<? extends Component> type = componentTypeForName(className);
                Component component = world.edit(newId).create(type);
                if (!(entry.getValue() instanceof Map<?, ?> fields)) {
                    throw new IllegalArgumentException("Component fields must be a JSON object");
                }
                restoreFields(component, fields);
            }
        }

        world.setDelta(0f);
        world.process();
        return idMapping;
    }

    private static void clearWorld(World world) {
        EntitySubscription subscription = world.getAspectSubscriptionManager().get(Aspect.all());
        IntBag entities = subscription.getEntities();

        // Copy IDs before iterating — deleting while reading the live bag
        // corrupts the bag's internal state and skips entities.
        int size = entities.size();
        int[] ids = new int[size];
        System.arraycopy(entities.getData(), 0, ids, 0, size);

        for (int i = 0; i < size; i++) {
            world.delete(ids[i]);
        }

        world.setDelta(0f);
        world.process();
    }

    /** Sentinel returned by {@link #snapshotValue} for types that cannot be serialized. */
    private static final Object SKIP = new Object();

    private static Map<String, Object> snapshotFields(Component component) {
        Map<String, Object> fieldValues = new LinkedHashMap<>();

        for (Field field : component.getClass().getFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }

            try {
                Object snapshotted = snapshotValue(field.get(component));
                if (snapshotted != SKIP) {
                    fieldValues.put(field.getName(), snapshotted);
                }
            } catch (IllegalAccessException e) {
                throw new IllegalArgumentException("Unable to read field " + field.getName(), e);
            }
        }

        return fieldValues;
    }

    private static Object snapshotValue(Object value) {
        if (value == null || value instanceof String || value instanceof Number || value instanceof Boolean) {
            return value;
        }
        if (value instanceof Enum<?> enumValue) {
            return enumValue.name();
        }
        if (value instanceof int[] arr) {
            List<Object> list = new ArrayList<>(arr.length);
            for (int v : arr) list.add(v);
            return list;
        }
        if (value instanceof float[] arr) {
            List<Object> list = new ArrayList<>(arr.length);
            for (float v : arr) list.add((double) v);
            return list;
        }
        if (value instanceof long[] arr) {
            List<Object> list = new ArrayList<>(arr.length);
            for (long v : arr) list.add(v);
            return list;
        }
        if (value instanceof double[] arr) {
            List<Object> list = new ArrayList<>(arr.length);
            for (double v : arr) list.add(v);
            return list;
        }
        if (value instanceof boolean[] arr) {
            List<Object> list = new ArrayList<>(arr.length);
            for (boolean v : arr) list.add(v);
            return list;
        }
        if (value instanceof short[] arr) {
            List<Object> list = new ArrayList<>(arr.length);
            for (short v : arr) list.add((int) v);
            return list;
        }
        if (value instanceof byte[] arr) {
            List<Object> list = new ArrayList<>(arr.length);
            for (byte v : arr) list.add((int) v);
            return list;
        }
        if (value instanceof char[] arr) {
            List<Object> list = new ArrayList<>(arr.length);
            for (char v : arr) list.add(String.valueOf(v));
            return list;
        }
        if (value instanceof String[] arr) {
            return new ArrayList<>(Arrays.asList(arr));
        }
        // Object fields (List, Map, custom classes) are not serializable — skip silently.
        return SKIP;
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends Component> componentTypeForName(String className) {
        try {
            Class<?> type = Class.forName(className);
            if (!Component.class.isAssignableFrom(type)) {
                throw new IllegalArgumentException(className + " is not an Artemis Component");
            }
            return (Class<? extends Component>) type;
        } catch (ClassNotFoundException e) {
            throw new IllegalArgumentException("Unknown component type: " + className, e);
        }
    }

    private static void restoreFields(Component component, Map<?, ?> fields) {
        for (Map.Entry<?, ?> entry : fields.entrySet()) {
            String fieldName = (String) entry.getKey();
            try {
                Field field = component.getClass().getField(fieldName);
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                field.set(component, coerceValue(field.getType(), entry.getValue()));
            } catch (NoSuchFieldException | IllegalAccessException e) {
                throw new IllegalArgumentException("Unable to restore field " + fieldName, e);
            }
        }
    }

    private static Object coerceValue(Class<?> targetType, Object value) {
        if (value == null) {
            return null;
        }
        if (targetType == String.class) {
            return value.toString();
        }
        if (targetType == int.class || targetType == Integer.class) {
            return ((Number) value).intValue();
        }
        if (targetType == long.class || targetType == Long.class) {
            return ((Number) value).longValue();
        }
        if (targetType == float.class || targetType == Float.class) {
            return ((Number) value).floatValue();
        }
        if (targetType == double.class || targetType == Double.class) {
            return ((Number) value).doubleValue();
        }
        if (targetType == boolean.class || targetType == Boolean.class) {
            return value;
        }
        if (targetType == short.class || targetType == Short.class) {
            return ((Number) value).shortValue();
        }
        if (targetType == byte.class || targetType == Byte.class) {
            return ((Number) value).byteValue();
        }
        if (targetType == char.class || targetType == Character.class) {
            String stringValue = value.toString();
            return stringValue.isEmpty() ? '\0' : stringValue.charAt(0);
        }
        if (targetType.isEnum()) {
            @SuppressWarnings({"rawtypes", "unchecked"})
            Object enumValue = Enum.valueOf((Class<? extends Enum>) targetType.asSubclass(Enum.class), value.toString());
            return enumValue;
        }
        if (targetType == int[].class) {
            List<?> list = (List<?>) value;
            int[] arr = new int[list.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = ((Number) list.get(i)).intValue();
            return arr;
        }
        if (targetType == float[].class) {
            List<?> list = (List<?>) value;
            float[] arr = new float[list.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = ((Number) list.get(i)).floatValue();
            return arr;
        }
        if (targetType == long[].class) {
            List<?> list = (List<?>) value;
            long[] arr = new long[list.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = ((Number) list.get(i)).longValue();
            return arr;
        }
        if (targetType == double[].class) {
            List<?> list = (List<?>) value;
            double[] arr = new double[list.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = ((Number) list.get(i)).doubleValue();
            return arr;
        }
        if (targetType == boolean[].class) {
            List<?> list = (List<?>) value;
            boolean[] arr = new boolean[list.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = (Boolean) list.get(i);
            return arr;
        }
        if (targetType == short[].class) {
            List<?> list = (List<?>) value;
            short[] arr = new short[list.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = ((Number) list.get(i)).shortValue();
            return arr;
        }
        if (targetType == byte[].class) {
            List<?> list = (List<?>) value;
            byte[] arr = new byte[list.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = ((Number) list.get(i)).byteValue();
            return arr;
        }
        if (targetType == char[].class) {
            List<?> list = (List<?>) value;
            char[] arr = new char[list.size()];
            for (int i = 0; i < arr.length; i++) {
                String s = list.get(i).toString();
                arr[i] = s.isEmpty() ? '\0' : s.charAt(0);
            }
            return arr;
        }
        if (targetType == String[].class) {
            List<?> list = (List<?>) value;
            String[] arr = new String[list.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = list.get(i) == null ? null : list.get(i).toString();
            return arr;
        }
        // Unsupported field type — silently skip (field was not included in the snapshot).
        return null;
    }

    private static final class Json {
        private Json() {}

        static String write(Object value) {
            StringBuilder out = new StringBuilder();
            writeValue(out, value);
            return out.toString();
        }

        static Object parse(String json) {
            return new Parser(json).parse();
        }

        private static void writeValue(StringBuilder out, Object value) {
            if (value == null) {
                out.append("null");
            } else if (value instanceof String stringValue) {
                out.append('"');
                for (int i = 0; i < stringValue.length(); i++) {
                    char ch = stringValue.charAt(i);
                    switch (ch) {
                        case '\\' -> out.append("\\\\");
                        case '"' -> out.append("\\\"");
                        case '\n' -> out.append("\\n");
                        case '\r' -> out.append("\\r");
                        case '\t' -> out.append("\\t");
                        default -> out.append(ch);
                    }
                }
                out.append('"');
            } else if (value instanceof Number || value instanceof Boolean) {
                out.append(value);
            } else if (value instanceof Map<?, ?> mapValue) {
                out.append('{');
                boolean first = true;
                for (Map.Entry<?, ?> entry : mapValue.entrySet()) {
                    if (!first) {
                        out.append(',');
                    }
                    first = false;
                    writeValue(out, entry.getKey().toString());
                    out.append(':');
                    writeValue(out, entry.getValue());
                }
                out.append('}');
            } else if (value instanceof List<?> listValue) {
                out.append('[');
                for (int i = 0; i < listValue.size(); i++) {
                    if (i > 0) {
                        out.append(',');
                    }
                    writeValue(out, listValue.get(i));
                }
                out.append(']');
            } else {
                throw new IllegalArgumentException("Unsupported JSON value: " + value.getClass().getName());
            }
        }

        private static final class Parser {
            private final String json;
            private int index;

            private Parser(String json) {
                this.json = json;
            }

            Object parse() {
                Object value = parseValue();
                skipWhitespace();
                if (index != json.length()) {
                    throw new IllegalArgumentException("Unexpected trailing JSON at position " + index);
                }
                return value;
            }

            private Object parseValue() {
                skipWhitespace();
                if (index >= json.length()) {
                    throw new IllegalArgumentException("Unexpected end of JSON");
                }

                char ch = json.charAt(index);
                return switch (ch) {
                    case '{' -> parseObject();
                    case '[' -> parseArray();
                    case '"' -> parseString();
                    case 't' -> parseLiteral("true", Boolean.TRUE);
                    case 'f' -> parseLiteral("false", Boolean.FALSE);
                    case 'n' -> parseLiteral("null", null);
                    default -> parseNumber();
                };
            }

            private Map<String, Object> parseObject() {
                expect('{');
                Map<String, Object> object = new LinkedHashMap<>();
                skipWhitespace();
                if (peek('}')) {
                    expect('}');
                    return object;
                }

                while (true) {
                    skipWhitespace();
                    String key = parseString();
                    skipWhitespace();
                    expect(':');
                    object.put(key, parseValue());
                    skipWhitespace();
                    if (peek('}')) {
                        expect('}');
                        return object;
                    }
                    expect(',');
                }
            }

            private List<Object> parseArray() {
                expect('[');
                List<Object> array = new ArrayList<>();
                skipWhitespace();
                if (peek(']')) {
                    expect(']');
                    return array;
                }

                while (true) {
                    array.add(parseValue());
                    skipWhitespace();
                    if (peek(']')) {
                        expect(']');
                        return array;
                    }
                    expect(',');
                }
            }

            private String parseString() {
                expect('"');
                StringBuilder value = new StringBuilder();

                while (index < json.length()) {
                    char ch = json.charAt(index++);
                    if (ch == '"') {
                        return value.toString();
                    }
                    if (ch == '\\') {
                        char escaped = json.charAt(index++);
                        switch (escaped) {
                            case '"', '\\', '/' -> value.append(escaped);
                            case 'n' -> value.append('\n');
                            case 'r' -> value.append('\r');
                            case 't' -> value.append('\t');
                            case 'b' -> value.append('\b');
                            case 'f' -> value.append('\f');
                            default -> throw new IllegalArgumentException("Unsupported escape sequence: \\" + escaped);
                        }
                    } else {
                        value.append(ch);
                    }
                }

                throw new IllegalArgumentException("Unterminated string");
            }

            private Object parseLiteral(String expected, Object value) {
                if (!json.startsWith(expected, index)) {
                    throw new IllegalArgumentException("Expected " + expected + " at position " + index);
                }
                index += expected.length();
                return value;
            }

            private Number parseNumber() {
                int start = index;
                while (index < json.length()) {
                    char ch = json.charAt(index);
                    if ((ch >= '0' && ch <= '9') || ch == '-' || ch == '+' || ch == '.' || ch == 'e' || ch == 'E') {
                        index++;
                    } else {
                        break;
                    }
                }

                String token = json.substring(start, index);
                if (token.contains(".") || token.contains("e") || token.contains("E")) {
                    return Double.parseDouble(token);
                }
                return Long.parseLong(token);
            }

            private boolean peek(char expected) {
                skipWhitespace();
                return index < json.length() && json.charAt(index) == expected;
            }

            private void expect(char expected) {
                skipWhitespace();
                if (index >= json.length() || json.charAt(index) != expected) {
                    throw new IllegalArgumentException("Expected '" + expected + "' at position " + index);
                }
                index++;
            }

            private void skipWhitespace() {
                while (index < json.length() && Character.isWhitespace(json.charAt(index))) {
                    index++;
                }
            }
        }
    }
}
