const fs = require('fs')
const path = require('path')

const manifestPath = path.resolve(__dirname, '../manifest.json')
const manifest = JSON.parse(fs.readFileSync(manifestPath, 'utf8'))
const appid = manifest['mp-weixin']?.appid || 'touristappid'
const buildRootConfigPath = path.resolve(__dirname, '../dist/build/project.config.json')
const mpWeixinConfigPath = path.resolve(__dirname, '../dist/build/mp-weixin/project.config.json')

function readConfig(configPath) {
  if (!fs.existsSync(configPath)) return {}
  return JSON.parse(fs.readFileSync(configPath, 'utf8'))
}

function writeConfig(configPath, config) {
  fs.writeFileSync(configPath, JSON.stringify(config, null, 2))
}

function normalizeConfig(config) {
  config.appid = appid
  config.compileType = config.compileType || 'miniprogram'
  config.setting = {
    ...(config.setting || {}),
    es6: true,
    postcss: true,
    minified: true,
    urlCheck: false,
  }
  return config
}

if (fs.existsSync(mpWeixinConfigPath)) {
  const config = normalizeConfig(readConfig(mpWeixinConfigPath))
  delete config.miniprogramRoot
  writeConfig(mpWeixinConfigPath, config)
}

const buildRootConfig = normalizeConfig(readConfig(buildRootConfigPath))
buildRootConfig.miniprogramRoot = 'mp-weixin/'
writeConfig(buildRootConfigPath, buildRootConfig)
