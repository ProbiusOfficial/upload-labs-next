# 初始化示例作品与一套常规滤镜模板
require 'json'
require 'fileutils'
DATA = ENV['DARKROOM_DATA'] || '/data/darkroom'
def sh(cmd) = system(cmd) or raise("seed command failed: #{cmd}")
sh("convert -size 640x420 gradient:'#8a5a20-#2c1e10' -seed 7 -blur 0x2 #{DATA}/photos/seed-dune.png")
sh("convert -size 640x420 plasma:'#20304a-#101418' #{DATA}/photos/seed-harbor.png")
sh("convert -size 640x420 xc:'#304238' -seed 11 -noise 3 -blur 0x1 #{DATA}/photos/seed-studio.png")
{ 'seed-dune.png' => ['dune-evening.png', 'PNG'], 'seed-harbor.png' => ['harbor-night.png', 'PNG'], 'seed-studio.png' => ['studio-portrait.png', 'PNG'] }.each do |f, meta|
  File.write("#{DATA}/photos/#{f}.meta", JSON.generate({ name: meta[0], fmt: meta[1], time: Time.now.strftime('%Y-%m-%d %H:%M') }))
end
File.write("#{DATA}/templates/seed-golden.json", JSON.generate({ 'name' => 'golden-hour', 'overlay' => 'Golden Hour · 暖调', 'credit' => 'Darkroom Studio', 'created' => Time.now.strftime('%Y-%m-%d %H:%M') }))
