subdir('wsi')
subdir('util')
subdir('spirv')
subdir('vulkan')
subdir('dxvk')

if get_option('enable_dxgi')
  subdir('dxgi')
endif

if get_option('enable_d3d10') or get_option('enable_d3d11')
  subdir('dxbc')
endif

if get_option('enable_d3d11')
  if not get_option('enable_dxgi')
    error('DXGI is required for D3D11.')
  endif
  subdir('d3d11')
endif

if get_option('enable_d3d10')
  if not get_option('enable_d3d11')
    error('D3D11 is required for D3D10.')
  endif
  subdir('d3d10')
endif

if get_option('enable_d3d9')
  subdir('dxso')
  subdir('d3d9')
endif

if get_option('enable_d3d8')
  if not get_option('enable_d3d9')
    error('D3D9 is required for D3D8.')
  endif
  subdir('d3d8')
endif

# qube: single combined shared library (libdxvk.so)
if get_option('dxvk_combined')
  dxvk_combined_whole = []
  dxvk_combined_libs  = [ dxvk_lib, spirv_lib, vkcommon_lib, wsi_lib, util_lib ]
  if get_option('enable_dxgi')
    dxvk_combined_whole += [ dxgi_dll ]
  endif
  if get_option('enable_d3d11')
    dxvk_combined_whole += [ d3d11_dll ]
    dxvk_combined_libs  += [ dxbc_lib ]
  endif
  if get_option('enable_d3d9')
    dxvk_combined_whole += [ d3d9_dll ]
    dxvk_combined_libs  += [ dxso_lib ]
  endif

  dxvk_combined_ld_args = []
  dxvk_combined_link_depends = []
  if platform != 'windows'
    dxvk_combined_ld_args      += [ '-Wl,--version-script', join_paths(meson.current_source_dir(), 'dxvk.sym') ]
    dxvk_combined_link_depends += files('dxvk.sym')
  endif

  dxvk_combined_so = shared_library('dxvk', [],
    link_whole          : dxvk_combined_whole,
    link_with           : dxvk_combined_libs,
    dependencies        : dxvk_extra_deps + wsi_deps,
    include_directories : dxvk_include_path,
    link_args           : dxvk_combined_ld_args,
    link_depends        : dxvk_combined_link_depends,
    install             : true,
  )
endif

# Nothing selected
if not get_option('enable_d3d8') and not get_option('enable_d3d9') and not get_option('enable_dxgi')
  warning('Nothing selected to be built.?')
endif
