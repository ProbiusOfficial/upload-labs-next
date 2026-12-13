package main

import (
	"archive/zip"
	"bytes"
	"crypto/hmac"
	"crypto/rand"
	"crypto/sha256"
	"encoding/base64"
	"encoding/gob"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"html/template"
	"io"
	"log"
	"net/http"
	"os"
	"path/filepath"
	"sort"
	"strings"
	"time"

	"github.com/PaulXu-cn/goeval"
)

const (
	listenAddr = ":8080"
	dataRoot   = "/data/loom"
	staticDir  = "/app/_loom"
)

type accountProfile struct {
	Name  string
	Path  string
	Power string
}

type entry struct {
	Name     string `json:"name"`
	Size     int64  `json:"size"`
	Modified string `json:"modified"`
	Dir      bool   `json:"dir"`
}

type crumb struct {
	Name string
	URL  string
}

type pageData struct {
	Title      string
	Active     string
	Crumbs     []crumb
	Notice     string
	Rows       []entry
	Target     string
	Package    string
	CheckState string
}

var (
	templates = template.Must(template.ParseGlob("/app/templates/*.html"))
	appSecret = mustSecret()
)

func mustSecret() []byte {
	b, err := os.ReadFile(filepath.Join(dataRoot, "secret.txt"))
	if err != nil {
		log.Fatalf("read session secret: %v", err)
	}
	if len(bytes.TrimSpace(b)) < 16 {
		log.Fatal("session secret is too short")
	}
	return bytes.TrimSpace(b)
}

func sign(value string) string {
	mac := hmac.New(sha256.New, appSecret)
	_, _ = mac.Write([]byte(value))
	return hex.EncodeToString(mac.Sum(nil))
}

func sessionValue(team string) string {
	raw := base64.RawURLEncoding.EncodeToString([]byte(team))
	return raw + "." + sign(raw)
}

func teamFromCookie(r *http.Request) (string, bool) {
	cookie, err := r.Cookie("loom_session")
	if err != nil {
		return "", false
	}
	parts := strings.Split(cookie.Value, ".")
	if len(parts) != 2 || !hmac.Equal([]byte(parts[1]), []byte(sign(parts[0]))) {
		return "", false
	}
	teamBytes, err := base64.RawURLEncoding.DecodeString(parts[0])
	if err != nil || len(teamBytes) == 0 || bytes.ContainsAny(teamBytes, "/\\") {
		return "", false
	}
	return string(teamBytes), true
}

func newTeam() (string, error) {
	buf := make([]byte, 8)
	if _, err := rand.Read(buf); err != nil {
		return "", err
	}
	team := "team-" + hex.EncodeToString(buf)
	root := filepath.Join(dataRoot, team)
	if err := os.MkdirAll(filepath.Join(root, "incoming"), 0o755); err != nil {
		return "", err
	}
	if err := os.WriteFile(filepath.Join(root, "quick-start.md"), []byte("# Loom Files workspace\n\nUpload a snapshot archive into the inbox, choose a restore folder, then run the integration check from the Operations page.\n"), 0o644); err != nil {
		return "", err
	}
	if err := os.WriteFile(filepath.Join(root, "incoming", "README.txt"), []byte("Snapshot archives placed in this inbox can be restored into a selected folder.\n"), 0o644); err != nil {
		return "", err
	}
	if err := writeProfile(root, accountProfile{Name: "Loom Operator", Path: root, Power: "operator"}); err != nil {
		return "", err
	}
	return team, nil
}

func writeProfile(root string, profile accountProfile) error {
	path := filepath.Join(root, "user.gob")
	file, err := os.Create(path)
	if err != nil {
		return err
	}
	defer file.Close()
	return gob.NewEncoder(file).Encode(profile)
}

func readProfile(root string) (accountProfile, error) {
	var profile accountProfile
	file, err := os.Open(filepath.Join(root, "user.gob"))
	if err != nil {
		return profile, err
	}
	defer file.Close()
	err = gob.NewDecoder(file).Decode(&profile)
	return profile, err
}

func teamFor(w http.ResponseWriter, r *http.Request) string {
	if team, ok := teamFromCookie(r); ok {
		return team
	}
	team, err := newTeam()
	if err != nil {
		http.Error(w, "无法初始化工作区", http.StatusInternalServerError)
		return ""
	}
	http.SetCookie(w, &http.Cookie{
		Name:     "loom_session",
		Value:    sessionValue(team),
		Path:     "/",
		HttpOnly: true,
		SameSite: http.SameSiteLaxMode,
	})
	return team
}

func workspaceOf(team string) string {
	return filepath.Join(dataRoot, team)
}

func inside(base, target string) bool {
	rel, err := filepath.Rel(base, target)
	return err == nil && rel != ".." && !strings.HasPrefix(rel, ".."+string(filepath.Separator))
}

func listEntries(dir string) ([]entry, error) {
	files, err := os.ReadDir(dir)
	if err != nil {
		return nil, err
	}
	items := make([]entry, 0, len(files))
	for _, file := range files {
		info, err := file.Info()
		if err != nil {
			return nil, err
		}
		if file.Name() == "user.gob" {
			continue
		}
		items = append(items, entry{
			Name:     file.Name(),
			Size:     info.Size(),
			Modified: info.ModTime().Format("2006-01-02 15:04"),
			Dir:      file.IsDir(),
		})
	}
	sort.Slice(items, func(i, j int) bool {
		if items[i].Dir != items[j].Dir {
			return items[i].Dir
		}
		return strings.ToLower(items[i].Name) < strings.ToLower(items[j].Name)
	})
	return items, nil
}

func writeJSON(w http.ResponseWriter, status int, value any) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(value)
}

func render(w http.ResponseWriter, status int, name string, data pageData) {
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	w.WriteHeader(status)
	if err := templates.ExecuteTemplate(w, "layout", data); err != nil {
		log.Printf("render %s: %v", name, err)
	}
}

func crumbTrail(parts ...string) []crumb {
	trail := []crumb{{Name: "workspace", URL: "/workspace"}}
	url := "/workspace"
	for _, part := range parts {
		if part == "" {
			continue
		}
		url += "/" + part
		trail = append(trail, crumb{Name: part, URL: url})
	}
	return trail
}

func pageEntries(team, folder string) ([]entry, error) {
	base := workspaceOf(team)
	target := filepath.Clean(base + "/" + folder)
	if !inside(base, target) {
		return nil, errors.New("folder is outside the workspace")
	}
	return listEntries(target)
}

func handleWorkspace(w http.ResponseWriter, r *http.Request) {
	team := teamFor(w, r)
	if team == "" {
		return
	}
	rows, err := pageEntries(team, "")
	if err != nil {
		http.Error(w, "无法读取工作区", http.StatusInternalServerError)
		return
	}
	render(w, http.StatusOK, "workspace", pageData{Title: "团队工作区", Active: "workspace", Crumbs: crumbTrail(), Rows: rows})
}

func handleIncoming(w http.ResponseWriter, r *http.Request) {
	team := teamFor(w, r)
	if team == "" {
		return
	}
	rows, err := pageEntries(team, "incoming")
	if err != nil {
		http.Error(w, "无法读取收件箱", http.StatusInternalServerError)
		return
	}
	render(w, http.StatusOK, "incoming", pageData{Title: "快照收件箱", Active: "incoming", Crumbs: crumbTrail("incoming"), Rows: rows, Target: "review/latest"})
}

func handleOperations(w http.ResponseWriter, r *http.Request) {
	team := teamFor(w, r)
	if team == "" {
		return
	}
	render(w, http.StatusOK, "operations", pageData{Title: "集成检查", Active: "operations", Crumbs: crumbTrail("operations"), Package: "fmt", CheckState: "检查输出会显示在这里。"})
}

func handleList(w http.ResponseWriter, r *http.Request) {
	team := teamFor(w, r)
	if team == "" {
		return
	}
	folder := r.URL.Query().Get("path")
	rows, err := pageEntries(team, folder)
	if err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"message": "目录不可用"})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"entries": rows})
}

func handleSnapshot(w http.ResponseWriter, r *http.Request) {
	team := teamFor(w, r)
	if team == "" {
		return
	}
	base := workspaceOf(team)
	w.Header().Set("Content-Type", "application/zip")
	w.Header().Set("Content-Disposition", fmt.Sprintf("attachment; filename=%q", "loom-snapshot.zip"))
	zipWriter := zip.NewWriter(w)
	defer zipWriter.Close()
	_ = filepath.Walk(base, func(path string, info os.FileInfo, err error) error {
		if err != nil || path == base {
			return err
		}
		rel, err := filepath.Rel(base, path)
		if err != nil {
			return err
		}
		rel = filepath.ToSlash(rel)
		if info.IsDir() {
			_, err = zipWriter.Create(rel + "/")
			return err
		}
		if info.Mode()&os.ModeSymlink != 0 || info.Size() > 8<<20 {
			return nil
		}
		writer, err := zipWriter.Create(rel)
		if err != nil {
			return err
		}
		file, err := os.Open(path)
		if err != nil {
			return err
		}
		defer file.Close()
		_, err = io.Copy(writer, file)
		return err
	})
}

func handleUpload(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		http.Error(w, "方法不允许", http.StatusMethodNotAllowed)
		return
	}
	team := teamFor(w, r)
	if team == "" {
		return
	}
	if err := r.ParseMultipartForm(32 << 20); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"message": "请求不是有效的表单"})
		return
	}
	file, header, err := r.FormFile("file")
	if err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"message": "请选择要保存的文件"})
		return
	}
	defer file.Close()
	ext := strings.ToLower(filepath.Ext(header.Filename))
	if ext == ".gob" || ext == ".go" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"message": "文件类型不支持"})
		return
	}
	name := filepath.Base(header.Filename)
	if name == "." || name == string(filepath.Separator) || name == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"message": "文件名不可用"})
		return
	}
	dest := filepath.Join(workspaceOf(team), "incoming", name)
	if err := os.Remove(dest); err != nil && !os.IsNotExist(err) {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"message": "无法替换同名文件"})
		return
	}
	out, err := os.Create(dest)
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"message": "保存失败"})
		return
	}
	defer out.Close()
	if _, err := io.Copy(out, file); err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"message": "保存失败"})
		return
	}
	writeJSON(w, http.StatusOK, map[string]string{"message": "已保存到 incoming/" + name, "path": "incoming/" + name})
}

func validEntryName(name string) bool {
	if name == "" || name == "." || name == ".." || filepath.IsAbs(name) || strings.Contains(name, "\\") {
		return false
	}
	parts := strings.Split(name, "/")
	for _, part := range parts {
		if part == ".." {
			return false
		}
	}
	return true
}

func extractSnapshot(zipPath, dest string) (int, error) {
	reader, err := zip.OpenReader(zipPath)
	if err != nil {
		return 0, err
	}
	defer reader.Close()
	if len(reader.File) > 200 {
		return 0, errors.New("snapshot has too many entries")
	}
	count := 0
	for _, item := range reader.File {
		if !validEntryName(item.Name) {
			return 0, errors.New("snapshot contains an unsupported entry")
		}
		mode := item.Mode()
		if mode&os.ModeSymlink != 0 || mode&os.ModeDir == 0 && !mode.IsRegular() {
			return 0, errors.New("snapshot contains an unsupported entry")
		}
		target := filepath.Join(dest, filepath.FromSlash(item.Name))
		if mode.IsDir() {
			if err := os.MkdirAll(target, 0o755); err != nil {
				return 0, err
			}
			continue
		}
		if item.UncompressedSize64 > 8<<20 {
			return 0, errors.New("snapshot entry is too large")
		}
		if err := os.MkdirAll(filepath.Dir(target), 0o755); err != nil {
			return 0, err
		}
		source, err := item.Open()
		if err != nil {
			return 0, err
		}
		out, err := os.Create(target)
		if err != nil {
			source.Close()
			return 0, err
		}
		_, copyErr := io.Copy(out, source)
		closeErr := out.Close()
		source.Close()
		if copyErr != nil || closeErr != nil {
			return 0, errors.New("snapshot entry could not be written")
		}
		count++
	}
	return count, nil
}

func handleRestore(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodGet {
		http.Error(w, "方法不允许", http.StatusMethodNotAllowed)
		return
	}
	team := teamFor(w, r)
	if team == "" {
		return
	}
	target := r.URL.Query().Get("target")
	if target == "" {
		target = "restored"
	}
	base := workspaceOf(team)
	inbox := filepath.Join(base, "incoming")
	dest := filepath.Clean(inbox + "/" + target)
	if err := os.MkdirAll(dest, 0o755); err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"message": "恢复目录不可用"})
		return
	}
	files, err := os.ReadDir(inbox)
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"message": "无法读取收件箱"})
		return
	}
	restored := 0
	processed := 0
	for _, item := range files {
		if item.IsDir() {
			continue
		}
		path := filepath.Join(inbox, item.Name())
		count, err := extractSnapshot(path, dest)
		if err != nil {
			if err == zip.ErrFormat || strings.Contains(err.Error(), "not a valid zip") {
				continue
			}
			writeJSON(w, http.StatusBadRequest, map[string]string{"message": "快照恢复失败：" + err.Error()})
			return
		}
		processed++
		restored += count
		if err := os.Remove(path); err != nil {
			writeJSON(w, http.StatusInternalServerError, map[string]string{"message": "快照已恢复，但无法移走原文件"})
			return
		}
	}
	if processed == 0 {
		writeJSON(w, http.StatusBadRequest, map[string]string{"message": "收件箱中没有可恢复的快照"})
		return
	}
	rel, _ := filepath.Rel(base, dest)
	if rel == "." {
		rel = "workspace"
	}
	writeJSON(w, http.StatusOK, map[string]string{"message": fmt.Sprintf("快照恢复完成：%d 个文件已写入 %s", restored, filepath.ToSlash(rel))})
}

func handleCheck(w http.ResponseWriter, r *http.Request) {
	team := teamFor(w, r)
	if team == "" {
		return
	}
	base := workspaceOf(team)
	profile, err := readProfile(base)
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"message": "无法读取账号资料"})
		return
	}
	if profile.Power != "admin" {
		writeJSON(w, http.StatusForbidden, map[string]string{"message": "当前账号没有执行该检查的权限"})
		return
	}
	pkg := r.URL.Query().Get("pkg")
	if pkg == "" {
		pkg = "fmt"
	}
	output, err := goeval.Eval("", "fmt.Println(\"integration checks completed\")", pkg)
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]string{"message": "集成检查运行失败"})
		return
	}
	w.Header().Set("Content-Type", "text/plain; charset=utf-8")
	_, _ = w.Write(output)
}

func main() {
	mux := http.NewServeMux()
	mux.Handle("/_loom/", http.StripPrefix("/_loom/", http.FileServer(http.Dir(staticDir))))
	mux.HandleFunc("/", func(w http.ResponseWriter, r *http.Request) {
		if r.URL.Path != "/" {
			http.NotFound(w, r)
			return
		}
		http.Redirect(w, r, "/workspace", http.StatusFound)
	})
	mux.HandleFunc("/workspace", handleWorkspace)
	mux.HandleFunc("/incoming", handleIncoming)
	mux.HandleFunc("/operations", handleOperations)
	mux.HandleFunc("/api/list", handleList)
	mux.HandleFunc("/api/snapshot", handleSnapshot)
	mux.HandleFunc("/api/upload", handleUpload)
	mux.HandleFunc("/api/restore", handleRestore)
	mux.HandleFunc("/api/check", handleCheck)
	server := &http.Server{Addr: listenAddr, Handler: mux, ReadHeaderTimeout: 5 * time.Second}
	log.Printf("loom files listening on %s", listenAddr)
	log.Fatal(server.ListenAndServe())
}

