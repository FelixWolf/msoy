//
// Build helper used by build.xml. Plain Java 8 with no dependencies; run via Ant, not shipped.

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

/**
 * Two jobs, both aimed at not redoing work whose inputs have not changed:
 *
 * <pre>
 * BuildTool check  STAMP INPUT...   prints "current" if STAMP matches the inputs, else "stale"
 * BuildTool record STAMP INPUT...   writes STAMP for the inputs
 * BuildTool gwt    [options] PAGE...  compiles the GWT pages that are out of date
 * </pre>
 *
 * An INPUT is a file, a directory (hashed recursively), or "=text" for a literal such as a
 * property value. Inputs are compared by content rather than by timestamp, so switching branches
 * and deleting files are handled. The generated build time is ignored, as otherwise nothing would
 * ever be up to date.
 */
public class BuildTool
{
    public static void main (String[] args) throws Exception
    {
        List<String> rest = Arrays.asList(args).subList(1, args.length);
        switch (args[0]) {
        case "check":
            System.out.print(isCurrent(Paths.get(rest.get(0)), fingerprint(rest)) ?
                             "current" : "stale");
            break;
        case "record":
            write(Paths.get(rest.get(0)), fingerprint(rest));
            break;
        case "gwt":
            new GwtBuild(rest).run();
            break;
        default:
            throw new IllegalArgumentException("Unknown command: " + args[0]);
        }
    }

    /** Compiles GWT pages in a few parallel JVMs, each of which compiles several pages. */
    protected static class GwtBuild
    {
        public GwtBuild (List<String> args)
        {
            for (int ii = 0; ii < args.size(); ii++) {
                String arg = args.get(ii);
                switch (arg) {
                case "-src": _srcs.add(Paths.get(args.get(++ii))); break;
                case "-classpath": _classpath = args.get(++ii); break;
                case "-out": _out = Paths.get(args.get(++ii)); break;
                case "-version": _version = args.get(++ii); break;
                case "-work": _work = Paths.get(args.get(++ii)); break;
                case "-style": _style = args.get(++ii); break;
                case "-heap": _heap = args.get(++ii); break;
                case "-jobs": _jobs = Integer.parseInt(args.get(++ii)); break;
                default:
                    _pages.addAll(Arrays.asList(arg.split(","))); break;
                }
            }
            if (_jobs <= 0) {
                // more than about four compilers fight over memory bandwidth and get slower
                _jobs = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 4));
            }
        }

        public void run () throws Exception
        {
            // things that affect every page
            MessageDigest common = digest();
            add(common, "style=" + _style);
            add(common, "version=" + _version);
            for (String entry : _classpath.split(File.pathSeparator)) {
                if (entry.endsWith(".jar")) {
                    addPath(common, Paths.get(entry));
                }
            }
            String commonHash = hex(common);

            List<String> stale = new ArrayList<>();
            List<String> hashes = new ArrayList<>();
            for (String page : _pages) {
                String hash = pageFingerprint(page, commonHash);
                if (!isCurrent(stamp(page), hash) ||
                    !Files.exists(pageDir(page).resolve(page + ".nocache.js"))) {
                    stale.add(page);
                    hashes.add(hash);
                }
            }
            System.out.println("GWT: " + (_pages.size() - stale.size()) + " of " +
                _pages.size() + " pages up to date.");
            if (stale.isEmpty()) {
                return;
            }

            // the .gwt.xml.in modules are given their real names outside of the source tree
            Path modules = _work.resolve("modules");
            deleteTree(modules);
            Files.createDirectories(modules);
            for (String page : _pages) {
                Files.copy(moduleFile(page), modules.resolve(page + ".gwt.xml"));
            }

            int jobs = Math.min(_jobs, stale.size());
            System.out.println("GWT: compiling " + stale + " in " + jobs + " JVM(s).");
            List<Process> procs = new ArrayList<>();
            Thread killer = new Thread(() -> procs.forEach(Process::destroyForcibly));
            Runtime.getRuntime().addShutdownHook(killer);
            boolean failed = false;
            for (int job = 0; job < jobs; job++) {
                List<String> mine = share(stale, job, jobs);
                Path dir = _work.resolve("job" + job);
                deleteTree(dir.resolve("war"));
                Files.createDirectories(dir);

                List<String> cmd = new ArrayList<>(Arrays.asList(
                    Paths.get(System.getProperty("java.home"), "bin", "java").toString(),
                    "-Djava.awt.headless=true", "-Xmx" + _heap, "-XX:ParallelGCThreads=3",
                    // compilers must not share a cache directory while running concurrently
                    "-Dgwt.persistentunitcachedir=" + dir.resolve("cache"),
                    "-cp", modules + File.pathSeparator + _classpath,
                    "com.google.gwt.dev.Compiler", "-localWorkers", "1", "-style", _style,
                    "-war", dir.resolve("war").toString()));
                cmd.addAll(mine);
                procs.add(new ProcessBuilder(cmd).redirectErrorStream(true)
                          .redirectOutput(dir.resolve("log").toFile()).start());
            }

            for (int job = 0; job < jobs; job++) {
                int code = procs.get(job).waitFor();
                Path dir = _work.resolve("job" + job);
                String log = new String(Files.readAllBytes(dir.resolve("log")),
                                        StandardCharsets.UTF_8);
                // the compiler does not always report errors through its exit code
                boolean bad = code != 0 || log.contains("[ERROR]");
                if (bad || log.contains("[WARN")) {
                    System.out.println(log);
                }
                if (bad) {
                    failed = true;
                    continue;
                }
                for (String page : share(stale, job, jobs)) {
                    Path built = dir.resolve("war").resolve(page);
                    gzipPages(built);
                    Files.deleteIfExists(stamp(page));
                    deleteTree(pageDir(page));
                    copyTree(built, pageDir(page));
                    write(stamp(page), hashes.get(stale.indexOf(page)));
                }
            }
            Runtime.getRuntime().removeShutdownHook(killer);
            if (failed) {
                System.out.println("The GWT build failed. See output for details.");
                System.exit(1);
            }
        }

        /** Hashes everything a page's module, and the modules it inherits, can see. */
        protected String pageFingerprint (String page, String commonHash) throws IOException
        {
            Set<String> modules = new TreeSet<>(), dirs = new TreeSet<>();
            addModule(page, modules, dirs);
            MessageDigest md = digest();
            add(md, commonHash);
            for (String module : modules) {
                addPath(md, moduleFile(module));
            }
            for (String dir : dirs) {
                for (Path src : _srcs) {
                    addPath(md, src.resolve(dir));
                }
            }
            return hex(md);
        }

        protected void addModule (String name, Set<String> modules, Set<String> dirs)
            throws IOException
        {
            Path file = moduleFile(name);
            if (file == null || !modules.add(name)) {
                return; // comes from a jar, which we hash separately, or was already handled
            }
            String xml = new String(Files.readAllBytes(file), StandardCharsets.UTF_8)
                .replaceAll("(?s)<!--.*?-->", "");
            int dot = name.lastIndexOf('.');
            String pkg = (dot < 0) ? "" : name.substring(0, dot + 1).replace('.', '/');
            Matcher m = PATH.matcher(xml);
            while (m.find()) {
                dirs.add(pkg + m.group(2));
            }
            // these are what GWT assumes if a module does not say
            dirs.add(pkg + "public");
            if (!xml.contains("<source ")) {
                dirs.add(pkg + "client");
            }
            m = INHERITS.matcher(xml);
            while (m.find()) {
                addModule(m.group(2), modules, dirs);
            }
        }

        protected Path moduleFile (String name)
        {
            String path = name.replace('.', '/') + ".gwt.xml";
            for (Path src : _srcs) {
                // prefer the template; a plain file next to one is a leftover of an old build
                for (String suffix : new String[] { ".in", "" }) {
                    Path file = src.resolve(path + suffix);
                    if (Files.exists(file)) {
                        return file;
                    }
                }
            }
            return null;
        }

        /** The frame page is not versioned, everything else is. */
        protected Path pageDir (String page)
        {
            return "frame".equals(page) ? _out.resolve(page) : _out.resolve(_version).resolve(page);
        }

        protected Path stamp (String page)
        {
            return _work.resolve(page + ".stamp");
        }

        protected static List<String> share (List<String> pages, int job, int jobs)
        {
            List<String> mine = new ArrayList<>();
            for (int ii = job; ii < pages.size(); ii += jobs) {
                mine.add(pages.get(ii));
            }
            return mine;
        }

        protected static void gzipPages (Path dir) throws IOException
        {
            for (Path file : files(dir)) {
                if (file.toString().endsWith(".cache.html")) {
                    try (OutputStream out = new GZIPOutputStream(
                             Files.newOutputStream(Paths.get(file + ".gz")))) {
                        Files.copy(file, out);
                    }
                }
            }
        }

        protected List<Path> _srcs = new ArrayList<>();
        protected List<String> _pages = new ArrayList<>();
        protected Path _out, _work;
        protected String _classpath, _version, _style = "OBF", _heap = "2g";
        protected int _jobs;

        protected static final Pattern PATH = Pattern.compile(
            "<(?:source|super-source|public)\\s[^>]*?path=([\"'])(.*?)\\1");
        protected static final Pattern INHERITS = Pattern.compile(
            "<inherits\\s[^>]*?name=([\"'])(.*?)\\1");
    }

    protected static String fingerprint (List<String> args) throws IOException
    {
        MessageDigest md = digest();
        for (String input : args.subList(1, args.size())) {
            if (input.startsWith("=")) {
                add(md, input);
            } else {
                addPath(md, Paths.get(input));
            }
        }
        return hex(md);
    }

    protected static void addPath (MessageDigest md, Path path) throws IOException
    {
        if (!Files.exists(path)) {
            add(md, "missing " + path);
            return;
        }
        for (Path file : Files.isDirectory(path) ? files(path) : Collections.singletonList(path)) {
            add(md, file.toString());
            byte[] data = Files.readAllBytes(file);
            if (file.getFileName().toString().startsWith("DeploymentConfig.")) {
                data = new String(data, StandardCharsets.UTF_8)
                    .replaceAll("(?m)^.*\\bbuildTime\\b.*$", "").getBytes(StandardCharsets.UTF_8);
            }
            add(md, String.valueOf(data.length));
            md.update(data);
        }
    }

    protected static List<Path> files (Path dir) throws IOException
    {
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(Files::isRegularFile).sorted().collect(Collectors.toList());
        }
    }

    protected static void add (MessageDigest md, String text)
    {
        md.update(text.getBytes(StandardCharsets.UTF_8));
        md.update((byte)0);
    }

    protected static MessageDigest digest ()
    {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    protected static String hex (MessageDigest md)
    {
        StringBuilder buf = new StringBuilder();
        for (byte b : md.digest()) {
            buf.append(String.format("%02x", b));
        }
        return buf.toString();
    }

    protected static boolean isCurrent (Path stamp, String hash) throws IOException
    {
        return Files.exists(stamp) &&
            hash.equals(new String(Files.readAllBytes(stamp), StandardCharsets.UTF_8));
    }

    protected static void write (Path file, String text) throws IOException
    {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    protected static void copyTree (Path from, Path to) throws IOException
    {
        for (Path file : files(from)) {
            Path dest = to.resolve(from.relativize(file).toString());
            Files.createDirectories(dest.getParent());
            Files.copy(file, dest, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    protected static void deleteTree (Path dir) throws IOException
    {
        if (!Files.exists(dir)) {
            return;
        }
        Files.walkFileTree(dir, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult visitFile (Path file, BasicFileAttributes attrs)
                throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult postVisitDirectory (Path sub, IOException ioe)
                throws IOException {
                if (ioe != null) {
                    throw ioe;
                }
                Files.delete(sub);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
